package kz.newt.eppclient.web.session;

import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.SecureRandom;
import java.text.ParseException;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import kz.gov.pki.kalkan.asn1.ASN1Encodable;
import kz.gov.pki.kalkan.asn1.ASN1EncodableVector;
import kz.gov.pki.kalkan.asn1.ASN1Object;
import kz.gov.pki.kalkan.asn1.ASN1OctetString;
import kz.gov.pki.kalkan.asn1.ASN1Set;
import kz.gov.pki.kalkan.asn1.ASN1TaggedObject;
import kz.gov.pki.kalkan.asn1.BERSet;
import kz.gov.pki.kalkan.asn1.DERBoolean;
import kz.gov.pki.kalkan.asn1.DEREncodable;
import kz.gov.pki.kalkan.asn1.DERInteger;
import kz.gov.pki.kalkan.asn1.DERNull;
import kz.gov.pki.kalkan.asn1.DERObjectIdentifier;
import kz.gov.pki.kalkan.asn1.DERSet;
import kz.gov.pki.kalkan.asn1.cmp.PKIFreeText;
import kz.gov.pki.kalkan.asn1.cms.Attribute;
import kz.gov.pki.kalkan.asn1.cms.CMSObjectIdentifiers;
import kz.gov.pki.kalkan.asn1.cms.ContentInfo;
import kz.gov.pki.kalkan.asn1.cms.IssuerAndSerialNumber;
import kz.gov.pki.kalkan.asn1.cms.SignedData;
import kz.gov.pki.kalkan.asn1.cms.SignerInfo;
import kz.gov.pki.kalkan.asn1.knca.KNCAObjectIdentifiers;
import kz.gov.pki.kalkan.asn1.pkcs.PKCSObjectIdentifiers;
import kz.gov.pki.kalkan.asn1.x509.AlgorithmIdentifier;
import kz.gov.pki.kalkan.asn1.x509.X509CertificateStructure;
import kz.gov.pki.kalkan.asn1.x509.X509Name;
import kz.gov.pki.kalkan.crypto.digests.GOST3411_2015_512Digest;
import kz.gov.pki.kalkan.tsp.MessageImprint;
import kz.gov.pki.kalkan.tsp.TSTInfo;
import kz.gov.pki.kalkan.tsp.TimeStampReq;
import kz.gov.pki.kalkan.tsp.TimeStampResp;

/**
 * Turns a detached CMS (CAdES-BES), such as NCALayer produces, into CAdES-T accepted by the
 * registry: the signature value of every signer is hashed with GOST 34.11-2015-512, an RFC 3161
 * timestamp under TSA policy 1.2.398.3.3.2.6.4 (TSA GOST 2015) is requested and stored as the
 * unsigned attribute id-aa-signatureTimeStampToken. An existing timestamp is replaced.
 *
 * <p>NCALayer and knca_provider_util can only request the TSA policies GOST (.1), RSA (.2) and GOST
 * GT (.3) from tsp.pki.gov.kz; the registry rejects them for GOST 2015 keys ("TSP: Untrusted
 * timestamp certificate chain"), which is why the client stamps the signature itself. No private
 * key is needed: unsigned attributes are outside the signed data. The signature, the signed
 * attributes and the certificates are kept byte for byte; this is checked before returning.
 *
 * <p>The hash and the ASN.1 structures come from the NCA RK KalkanCrypt provider, used as a
 * library: it is not registered as a JCA provider. The token is bound to the request (policy,
 * nonce, message imprint). The TSA signature and certificate chain are verified by the registry.
 */
public final class CadesTimestamp {
    /** TSA policy of the NCA RK GOST 34.10-2015 timestamp service. */
    public static final String GOST2015_POLICY = "1.2.398.3.3.2.6.4";

    /** NCA RK test timestamp service, used with the OT&amp;E registry. */
    public static final URI TEST_TSA = URI.create("http://test.pki.gov.kz/tsp/");

    /** NCA RK production timestamp service. */
    public static final URI PRODUCTION_TSA = URI.create("http://tsp.pki.gov.kz/");

    /** GOST 34.11-2015 with a 512-bit digest (Streebog-512), in the NCA RK OID arc. */
    static final DERObjectIdentifier GOST3411_2015_512 = KNCAObjectIdentifiers.gost3411_2015_512;

    private static final DERObjectIdentifier POLICY = KNCAObjectIdentifiers.tsa_gost2015_policy;
    private static final int MAX_RESPONSE_BYTES = 1024 * 1024;
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Sends a DER TimeStampReq and returns the DER TimeStampResp. */
    @FunctionalInterface
    interface Transport {
        byte[] exchange(byte[] request) throws IOException;
    }

    /**
     * The stamped signature and what the operator should see about it.
     *
     * @param base64Cms CAdES-T in Base64, ready for kz-law-ext:signatureValue
     * @param timestamp TSA time of the first signer's token
     * @param policy TSA policy of that token
     * @param signer subject common name of the first signer certificate, or empty
     * @param identity IIN and BIN of that certificate as "ИИН …, БИН …", or empty
     * @param notAfter end of validity of that certificate, or null when it is not embedded
     */
    public record Result(
            String base64Cms,
            Instant timestamp,
            String policy,
            String signer,
            String identity,
            Instant notAfter) {}

    private CadesTimestamp() {}

    /**
     * Picks the timestamp service that matches the EPP server: the NCA test service for the
     * OT&amp;E registry, the production service otherwise.
     *
     * @param eppHost host name of the connected EPP server, may be null
     * @return TSA address
     */
    public static URI serviceFor(String eppHost) {
        String host = eppHost == null ? "" : eppHost.trim().toLowerCase(Locale.ROOT);
        return host.startsWith("testepp.") || host.startsWith("ote.") || host.contains(".ote.")
                ? TEST_TSA
                : PRODUCTION_TSA;
    }

    /**
     * Whether the EPP server is the OT&amp;E registry, where NCA test certificates are used.
     *
     * @param eppHost host name of the connected EPP server, may be null
     * @return true when {@link #serviceFor} returns the test service
     */
    public static boolean testCertificates(String eppHost) {
        return TEST_TSA.equals(serviceFor(eppHost));
    }

    /**
     * Requests the timestamp over HTTP and embeds it. Blocks for up to about 40 seconds; call it
     * off the UI thread and off the EPP worker.
     *
     * @param base64Cms detached CMS signature in Base64
     * @param tsa timestamp service
     * @return stamped signature
     * @throws IOException if the service cannot be reached or answers with an error
     * @throws IllegalArgumentException if the signature or the token is not acceptable
     */
    public static Result apply(String base64Cms, URI tsa) throws IOException {
        HttpClient http =
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(10))
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build();
        return apply(base64Cms, request -> post(http, tsa, request));
    }

    static Result apply(String base64Cms, Transport transport) throws IOException {
        byte[] der;
        try {
            // NCALayer returns the CMS as a PEM block; whitespace and armors are removed first.
            der =
                    Base64.getDecoder()
                            .decode(
                                    base64Cms
                                            .replaceAll("-----(BEGIN|END) [A-Z0-9 ]+-----", "")
                                            .replaceAll("\\s", ""));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Подпись не в формате Base64", exception);
        }
        ContentInfo contentInfo = contentInfo(der);
        SignedData signedData = SignedData.getInstance(contentInfo.getContent());
        if (signedData.getEncapContentInfo().getContent() != null)
            throw new IllegalArgumentException(
                    "Подпись содержит документ; реестру нужна открепленная подпись (CMS Detached)");
        List<DEREncodable> signers = elements(signedData.getSignerInfos());
        if (signers.isEmpty()) throw new IllegalArgumentException("В подписи нет подписантов");

        ASN1EncodableVector stamped = new ASN1EncodableVector();
        TSTInfo first = null;
        for (DEREncodable element : signers) {
            SignerInfo signer = SignerInfo.getInstance(element);
            byte[] signature = signer.getEncryptedDigest().getOctets();
            ContentInfo token = requestToken(signature, transport);
            if (first == null) first = tstInfo(token);
            stamped.add(withToken(signer, token));
        }
        // BERSet keeps the order of the signers; the DER output still uses definite lengths.
        SignedData result =
                new SignedData(
                        signedData.getDigestAlgorithms(),
                        signedData.getEncapContentInfo(),
                        signedData.getCertificates(),
                        signedData.getCRLs(),
                        new BERSet(stamped));
        byte[] encoded =
                new ContentInfo(CMSObjectIdentifiers.signedData, result)
                        .getEncoded(ASN1Encodable.DER);
        checkUnchanged(signedData, SignedData.getInstance(contentInfo(encoded).getContent()));

        X509CertificateStructure certificate = signerCertificate(signedData);
        return new Result(
                Base64.getEncoder().encodeToString(encoded),
                instant(first),
                first.getPolicy().getId(),
                certificate == null ? "" : value(certificate.getSubject(), X509Name.CN),
                certificate == null ? "" : identity(certificate.getSubject()),
                certificate == null ? null : certificate.getEndDate().getDate().toInstant());
    }

    /** Asks the TSA for a token over the GOST 34.11-2015-512 hash of the signature value. */
    private static ContentInfo requestToken(byte[] signature, Transport transport)
            throws IOException {
        byte[] digest = streebog512(signature);
        BigInteger nonce = new BigInteger(63, RANDOM);
        MessageImprint imprint =
                new MessageImprint(
                        new AlgorithmIdentifier(GOST3411_2015_512, DERNull.INSTANCE), digest);
        TimeStampReq request =
                new TimeStampReq(imprint, POLICY, new DERInteger(nonce), DERBoolean.TRUE, null);
        byte[] answer = transport.exchange(request.getEncoded(ASN1Encodable.DER));
        TimeStampResp response;
        try {
            response = TimeStampResp.getInstance(ASN1Object.fromByteArray(answer));
        } catch (IOException | RuntimeException exception) {
            // The ASN.1 parser reports malformed input with assorted runtime exceptions.
            throw new IOException("Сервис меток времени вернул не ответ RFC 3161", exception);
        }
        int status = response.getStatus().getStatus().intValue();
        if ((status != 0 && status != 1) || response.getTimeStampToken() == null)
            throw new IOException(
                    "Сервис меток времени отказал: статус "
                            + status
                            + statusText(response)
                            + " (политика "
                            + GOST2015_POLICY
                            + ")");
        ContentInfo token = response.getTimeStampToken();
        TSTInfo info = tstInfo(token);
        if (!POLICY.equals(info.getPolicy()))
            throw new IllegalArgumentException(
                    "Метка времени выдана по политике "
                            + info.getPolicy().getId()
                            + " вместо "
                            + GOST2015_POLICY);
        if (info.getNonce() == null || !nonce.equals(info.getNonce().getValue()))
            throw new IllegalArgumentException(
                    "Метка времени не относится к этому запросу (nonce)");
        MessageImprint returned = info.getMessageImprint();
        if (!GOST3411_2015_512.equals(returned.getHashAlgorithm().getObjectId())
                || !Arrays.equals(digest, returned.getHashedMessage()))
            throw new IllegalArgumentException("Метка времени не покрывает значение подписи");
        if (info.getGenTime() == null)
            throw new IllegalArgumentException("В метке времени нет времени");
        return token;
    }

    /** Replaces any timestamp of the signer by {@code token}; signed parts stay untouched. */
    private static SignerInfo withToken(SignerInfo signer, ContentInfo token) {
        ASN1EncodableVector unsigned = new ASN1EncodableVector();
        for (DEREncodable element : elements(signer.getUnauthenticatedAttributes())) {
            Attribute attribute = Attribute.getInstance(element);
            if (!PKCSObjectIdentifiers.id_aa_signatureTimeStampToken.equals(
                    attribute.getAttrType())) unsigned.add(attribute);
        }
        unsigned.add(
                new Attribute(
                        PKCSObjectIdentifiers.id_aa_signatureTimeStampToken, new DERSet(token)));
        return new SignerInfo(
                signer.getSID(),
                signer.getDigestAlgorithm(),
                signer.getAuthenticatedAttributes(),
                signer.getDigestEncryptionAlgorithm(),
                signer.getEncryptedDigest(),
                new BERSet(unsigned));
    }

    /** Guards against re-encoding that would break the signature or the certificate chain. */
    private static void checkUnchanged(SignedData before, SignedData after) throws IOException {
        List<DEREncodable> was = elements(before.getSignerInfos());
        List<DEREncodable> now = elements(after.getSignerInfos());
        boolean same =
                Arrays.equals(encoded(before.getCertificates()), encoded(after.getCertificates()))
                        && Arrays.equals(
                                encoded(before.getEncapContentInfo()),
                                encoded(after.getEncapContentInfo()))
                        && was.size() == now.size();
        for (int i = 0; same && i < was.size(); i++) {
            SignerInfo signer = SignerInfo.getInstance(was.get(i));
            SignerInfo stamped = SignerInfo.getInstance(now.get(i));
            same =
                    Arrays.equals(
                                    encoded(signer.getAuthenticatedAttributes()),
                                    encoded(stamped.getAuthenticatedAttributes()))
                            && Arrays.equals(
                                    signer.getEncryptedDigest().getOctets(),
                                    stamped.getEncryptedDigest().getOctets())
                            && Arrays.equals(encoded(signer.getSID()), encoded(stamped.getSID()));
        }
        if (!same)
            throw new IllegalStateException(
                    "Подпись изменилась при добавлении метки времени; отправка отменена");
    }

    private static byte[] encoded(ASN1Encodable value) throws IOException {
        return value == null ? new byte[0] : value.getEncoded(ASN1Encodable.DER);
    }

    private static List<DEREncodable> elements(ASN1Set set) {
        if (set == null) return List.of();
        DEREncodable[] out = new DEREncodable[set.size()];
        for (int i = 0; i < out.length; i++) out[i] = set.getObjectAt(i);
        return List.of(out);
    }

    private static byte[] post(HttpClient http, URI tsa, byte[] request) throws IOException {
        HttpRequest httpRequest =
                HttpRequest.newBuilder(tsa)
                        .timeout(Duration.ofSeconds(30))
                        .header("Content-Type", "application/timestamp-query")
                        .POST(HttpRequest.BodyPublishers.ofByteArray(request))
                        .build();
        HttpResponse<byte[]> response;
        try {
            response = http.send(httpRequest, HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("Запрос метки времени прерван", exception);
        }
        byte[] body = response.body();
        if (response.statusCode() != 200)
            throw new IOException(
                    "Сервис меток времени " + tsa + " ответил HTTP " + response.statusCode());
        if (body == null || body.length == 0 || body.length > MAX_RESPONSE_BYTES)
            throw new IOException("Сервис меток времени вернул пустой или слишком большой ответ");
        return body;
    }

    private static ContentInfo contentInfo(byte[] der) {
        ContentInfo contentInfo;
        try {
            contentInfo = ContentInfo.getInstance(ASN1Object.fromByteArray(der));
        } catch (IOException | RuntimeException exception) {
            // The ASN.1 parser reports malformed input with assorted runtime exceptions.
            throw new IllegalArgumentException("Файл не является подписью CMS", exception);
        }
        if (!CMSObjectIdentifiers.signedData.equals(contentInfo.getContentType()))
            throw new IllegalArgumentException("Файл не является подписью CMS SignedData");
        return contentInfo;
    }

    private static TSTInfo tstInfo(ContentInfo token) {
        try {
            SignedData signed = SignedData.getInstance(token.getContent());
            ContentInfo encapsulated = signed.getEncapContentInfo();
            if (!PKCSObjectIdentifiers.id_ct_TSTInfo.equals(encapsulated.getContentType())
                    || encapsulated.getContent() == null)
                throw new IllegalArgumentException(
                        "Ответ сервиса меток времени не содержит TSTInfo");
            return TSTInfo.getInstance(
                    ASN1Object.fromByteArray(
                            ASN1OctetString.getInstance(encapsulated.getContent()).getOctets()));
        } catch (IOException | IllegalStateException | ClassCastException exception) {
            throw new IllegalArgumentException("TSTInfo метки времени повреждён", exception);
        }
    }

    private static String statusText(TimeStampResp response) {
        PKIFreeText text = response.getStatus().getStatusString();
        if (text == null || text.size() == 0) return "";
        StringBuilder out = new StringBuilder(": ");
        for (int i = 0; i < text.size(); i++) {
            if (i > 0) out.append("; ");
            out.append(text.getStringAt(i).getString());
        }
        return out.toString();
    }

    private static Instant instant(TSTInfo info) {
        try {
            return info.getGenTime().getDate().toInstant();
        } catch (ParseException exception) {
            throw new IllegalArgumentException("Время метки не разобрано", exception);
        }
    }

    /** First certificate whose issuer and serial number match the first signer. */
    private static X509CertificateStructure signerCertificate(SignedData signedData) {
        SignerInfo signer = SignerInfo.getInstance(signedData.getSignerInfos().getObjectAt(0));
        var sid = signer.getSID();
        for (DEREncodable element : elements(signedData.getCertificates())) {
            if (element instanceof ASN1TaggedObject) continue;
            X509CertificateStructure certificate = X509CertificateStructure.getInstance(element);
            if (sid.isTagged()) return certificate;
            var issuerSerial = IssuerAndSerialNumber.getInstance(sid.getId());
            if (issuerSerial.getName().equals(certificate.getIssuer())
                    && issuerSerial.getSerialNumber().equals(certificate.getSerialNumber()))
                return certificate;
        }
        return null;
    }

    private static String identity(X509Name subject) {
        String serial = value(subject, X509Name.SERIALNUMBER);
        String unit = value(subject, X509Name.OU);
        StringBuilder out = new StringBuilder();
        if (serial.startsWith("IIN")) out.append("ИИН ").append(serial.substring(3));
        if (unit.startsWith("BIN"))
            out.append(out.isEmpty() ? "" : ", ").append("БИН ").append(unit.substring(3));
        return out.toString();
    }

    private static String value(X509Name name, DERObjectIdentifier type) {
        var values = name.getValues(type);
        return values.isEmpty() ? "" : String.valueOf(values.get(0));
    }

    static byte[] streebog512(byte[] data) {
        GOST3411_2015_512Digest digest = new GOST3411_2015_512Digest();
        digest.update(data, 0, data.length);
        byte[] out = new byte[digest.getDigestSize()];
        digest.doFinal(out, 0);
        return out;
    }
}
