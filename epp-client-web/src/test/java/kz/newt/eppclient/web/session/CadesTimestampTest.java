package kz.newt.eppclient.web.session;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigInteger;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.Vector;
import kz.gov.pki.kalkan.asn1.ASN1Encodable;
import kz.gov.pki.kalkan.asn1.ASN1EncodableVector;
import kz.gov.pki.kalkan.asn1.ASN1Object;
import kz.gov.pki.kalkan.asn1.ASN1OctetString;
import kz.gov.pki.kalkan.asn1.ASN1Set;
import kz.gov.pki.kalkan.asn1.BERSet;
import kz.gov.pki.kalkan.asn1.DERBitString;
import kz.gov.pki.kalkan.asn1.DERGeneralizedTime;
import kz.gov.pki.kalkan.asn1.DERInteger;
import kz.gov.pki.kalkan.asn1.DERNull;
import kz.gov.pki.kalkan.asn1.DERObjectIdentifier;
import kz.gov.pki.kalkan.asn1.DEROctetString;
import kz.gov.pki.kalkan.asn1.DERSequence;
import kz.gov.pki.kalkan.asn1.DERSet;
import kz.gov.pki.kalkan.asn1.DERUTF8String;
import kz.gov.pki.kalkan.asn1.cmp.PKIFreeText;
import kz.gov.pki.kalkan.asn1.cmp.PKIStatusInfo;
import kz.gov.pki.kalkan.asn1.cms.Attribute;
import kz.gov.pki.kalkan.asn1.cms.CMSAttributes;
import kz.gov.pki.kalkan.asn1.cms.CMSObjectIdentifiers;
import kz.gov.pki.kalkan.asn1.cms.ContentInfo;
import kz.gov.pki.kalkan.asn1.cms.IssuerAndSerialNumber;
import kz.gov.pki.kalkan.asn1.cms.SignedData;
import kz.gov.pki.kalkan.asn1.cms.SignerIdentifier;
import kz.gov.pki.kalkan.asn1.cms.SignerInfo;
import kz.gov.pki.kalkan.asn1.knca.KNCAObjectIdentifiers;
import kz.gov.pki.kalkan.asn1.pkcs.PKCSObjectIdentifiers;
import kz.gov.pki.kalkan.asn1.x509.AlgorithmIdentifier;
import kz.gov.pki.kalkan.asn1.x509.SubjectPublicKeyInfo;
import kz.gov.pki.kalkan.asn1.x509.Time;
import kz.gov.pki.kalkan.asn1.x509.V3TBSCertificateGenerator;
import kz.gov.pki.kalkan.asn1.x509.X509CertificateStructure;
import kz.gov.pki.kalkan.asn1.x509.X509Name;
import kz.gov.pki.kalkan.tsp.MessageImprint;
import kz.gov.pki.kalkan.tsp.TSTInfo;
import kz.gov.pki.kalkan.tsp.TimeStampReq;
import kz.gov.pki.kalkan.tsp.TimeStampResp;
import org.junit.jupiter.api.Test;

class CadesTimestampTest {
    private static final DERObjectIdentifier GOST_2015_512_SIGNATURE =
            new DERObjectIdentifier("1.2.398.3.10.1.1.2.3.2");
    private static final X509Name ISSUER = name(List.of(X509Name.CN), List.of("NCA TEST"));
    private static final Instant GEN_TIME = Instant.parse("2026-11-26T06:13:10Z");
    private static final int GRANTED = 0;
    private static final int REJECTION = 2;

    /**
     * Known answer from a signature the registry accepted on 26.11.2026: the NCA test TSA put this
     * GOST 34.11-2015-512 imprint over that signature value, so Kalkan's GOST 34.11-2015-512 is the
     * hash the TSA and the registry use.
     */
    @Test
    void streebogMatchesTheImprintOfTheNcaTimestampService() {
        HexFormat hex = HexFormat.of();
        byte[] signatureValue =
                hex.parseHex(
                        "7737C12103B266F0A85F3C9E1A83DB34B0882042BDFA8C54C292818476A28227"
                                + "3829B625CA667E7EEE7F71F13FAC88E928A23FEB3DBC1B8DE004EAD73E16399F"
                                + "AB03679F99D7A39D901A160B73D6C52107AB9CF3D5B81182CDD47DB859C7024E"
                                + "D9D2E2F74E323EE3DC5C15AC59322497093DA0C9D64774A0A8F487E5B9554C8E");
        assertEquals(
                "8668684fae68bd537281b71d3b3acaed0701a0810c16e6c287e842e471f1562c"
                        + "ae4565a93233111c7288e0951a6252c5cec4554319d6742407edeafee44090b7",
                hex.formatHex(CadesTimestamp.streebog512(signatureValue)));
    }

    @Test
    void kalkanIdentifiersAreTheOnesTheRegistryExpects() {
        assertEquals(
                CadesTimestamp.GOST2015_POLICY, KNCAObjectIdentifiers.tsa_gost2015_policy.getId());
        assertEquals("1.2.398.3.10.1.3.3", CadesTimestamp.GOST3411_2015_512.getId());
    }

    @Test
    void addsAGost2015TokenAndKeepsTheSignedPartsByteForByte() throws Exception {
        byte[] signature = signatureBytes(1);
        String cms = cms(List.of(signature), null, true);
        List<TimeStampReq> requests = new ArrayList<>();

        CadesTimestamp.Result result =
                CadesTimestamp.apply(cms, request -> tsa(request, requests, null, null));

        assertEquals(1, requests.size());
        TimeStampReq request = requests.getFirst();
        assertEquals(CadesTimestamp.GOST2015_POLICY, request.getReqPolicy().getId());
        assertTrue(request.getCertReq().isTrue());
        assertEquals(
                CadesTimestamp.GOST3411_2015_512,
                request.getMessageImprint().getHashAlgorithm().getObjectId());
        assertArrayEquals(
                CadesTimestamp.streebog512(signature),
                request.getMessageImprint().getHashedMessage());

        SignedData before = signedData(cms);
        SignedData after = signedData(result.base64Cms());
        assertNull(after.getEncapContentInfo().getContent(), "must stay detached");
        assertArrayEquals(encode(before.getCertificates()), encode(after.getCertificates()));
        SignerInfo was = SignerInfo.getInstance(before.getSignerInfos().getObjectAt(0));
        SignerInfo now = SignerInfo.getInstance(after.getSignerInfos().getObjectAt(0));
        assertArrayEquals(
                encode(was.getAuthenticatedAttributes()), encode(now.getAuthenticatedAttributes()));
        assertArrayEquals(signature, now.getEncryptedDigest().getOctets());
        List<Attribute> tokens = timestamps(now);
        assertEquals(1, tokens.size());
        TSTInfo info = tstInfo(tokens.getFirst());
        assertEquals(CadesTimestamp.GOST2015_POLICY, info.getPolicy().getId());

        assertEquals(CadesTimestamp.GOST2015_POLICY, result.policy());
        assertEquals(GEN_TIME, result.timestamp());
        assertEquals("ТЕСТОВ ТЕСТ", result.signer());
        assertEquals("ИИН 123456789011, БИН 123456789021", result.identity());
        assertEquals(Instant.parse("2027-05-08T07:10:15Z"), result.notAfter());
    }

    @Test
    void keepsTheOrderOfSeveralSigners() throws Exception {
        // DER sorting of a SET OF would put the second signer first.
        byte[] high = new byte[128];
        byte[] low = new byte[128];
        Arrays.fill(high, (byte) 0x7f);
        Arrays.fill(low, (byte) 0x01);
        List<TimeStampReq> requests = new ArrayList<>();

        CadesTimestamp.Result result =
                CadesTimestamp.apply(
                        cms(List.of(high, low), null, true),
                        request -> tsa(request, requests, null, null));

        assertEquals(2, requests.size());
        ASN1Set signers = signedData(result.base64Cms()).getSignerInfos();
        assertEquals(2, signers.size());
        SignerInfo first = SignerInfo.getInstance(signers.getObjectAt(0));
        SignerInfo second = SignerInfo.getInstance(signers.getObjectAt(1));
        assertArrayEquals(high, first.getEncryptedDigest().getOctets());
        assertArrayEquals(low, second.getEncryptedDigest().getOctets());
        assertArrayEquals(
                CadesTimestamp.streebog512(low),
                tstInfo(timestamps(second).getFirst()).getMessageImprint().getHashedMessage());
    }

    /**
     * NCALayer answers basics.sign with a PEM block; the client must accept it like plain Base64.
     */
    @Test
    void acceptsThePemBlockNcaLayerReturns() throws Exception {
        String cms = cms(List.of(signatureBytes(8)), null, true);
        String pem =
                "-----BEGIN CMS-----\r\n"
                        + cms.replaceAll("(.{64})", "$1\r\n")
                        + "\r\n-----END CMS-----\r\n";
        List<TimeStampReq> requests = new ArrayList<>();

        CadesTimestamp.Result result =
                CadesTimestamp.apply(pem, request -> tsa(request, requests, null, null));

        assertEquals(1, requests.size());
        SignedData before = signedData(cms);
        SignedData after = signedData(result.base64Cms());
        assertArrayEquals(encode(before.getCertificates()), encode(after.getCertificates()));
    }

    @Test
    void replacesAnRsaTimestampAndKeepsOtherUnsignedAttributes() throws Exception {
        DERObjectIdentifier other = new DERObjectIdentifier("1.2.3.4.5");
        ASN1EncodableVector unsigned = new ASN1EncodableVector();
        unsigned.add(
                new Attribute(
                        PKCSObjectIdentifiers.id_aa_signatureTimeStampToken,
                        new DERSet(new DERUTF8String("old RSA token"))));
        unsigned.add(new Attribute(other, new DERSet(new DERUTF8String("kept"))));
        String cms = cms(List.of(signatureBytes(2)), new BERSet(unsigned), true);

        CadesTimestamp.Result result =
                CadesTimestamp.apply(cms, request -> tsa(request, new ArrayList<>(), null, null));

        SignerInfo signer =
                SignerInfo.getInstance(
                        signedData(result.base64Cms()).getSignerInfos().getObjectAt(0));
        List<Attribute> tokens = timestamps(signer);
        assertEquals(1, tokens.size());
        assertEquals(
                CadesTimestamp.GOST2015_POLICY, tstInfo(tokens.getFirst()).getPolicy().getId());
        boolean kept = false;
        ASN1Set attributes = signer.getUnauthenticatedAttributes();
        for (int i = 0; i < attributes.size(); i++)
            kept |= other.equals(Attribute.getInstance(attributes.getObjectAt(i)).getAttrType());
        assertTrue(kept);
    }

    @Test
    void rejectsATokenUnderAnotherPolicy() {
        String cms = cms(List.of(signatureBytes(3)), null, true);
        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class,
                        () ->
                                CadesTimestamp.apply(
                                        cms,
                                        request ->
                                                tsa(
                                                        request,
                                                        new ArrayList<>(),
                                                        "1.2.398.3.3.2.6.2",
                                                        null)));
        assertTrue(failure.getMessage().contains("1.2.398.3.3.2.6.2"), failure.getMessage());
    }

    @Test
    void rejectsATokenOverOtherData() {
        String cms = cms(List.of(signatureBytes(4)), null, true);
        IllegalArgumentException failure =
                assertThrows(
                        IllegalArgumentException.class,
                        () ->
                                CadesTimestamp.apply(
                                        cms,
                                        request ->
                                                tsa(
                                                        request,
                                                        new ArrayList<>(),
                                                        null,
                                                        new byte[64])));
        assertTrue(failure.getMessage().contains("не покрывает"), failure.getMessage());
    }

    @Test
    void reportsARefusalOfTheTimestampService() throws IOException {
        String cms = cms(List.of(signatureBytes(5)), null, true);
        byte[] refusal =
                encode(
                        new TimeStampResp(
                                new PKIStatusInfo(
                                        REJECTION,
                                        new PKIFreeText(
                                                new DERUTF8String(
                                                        "Missing certificate or key error!"))),
                                null));
        IOException failure =
                assertThrows(
                        IOException.class, () -> CadesTimestamp.apply(cms, request -> refusal));
        assertTrue(failure.getMessage().contains("Missing certificate"), failure.getMessage());
    }

    @Test
    void reportsAnAnswerThatIsNotATimestampResponse() {
        String cms = cms(List.of(signatureBytes(7)), null, true);
        IOException failure =
                assertThrows(
                        IOException.class,
                        () ->
                                CadesTimestamp.apply(
                                        cms, request -> "<html>Bad gateway</html>".getBytes()));
        assertTrue(failure.getMessage().contains("RFC 3161"), failure.getMessage());
    }

    @Test
    void refusesAnAttachedSignature() {
        String cms = cms(List.of(signatureBytes(6)), null, false);
        assertThrows(
                IllegalArgumentException.class, () -> CadesTimestamp.apply(cms, request -> fail()));
    }

    @Test
    void refusesSomethingThatIsNotACms() {
        String notCms = Base64.getEncoder().encodeToString("not a signature".getBytes());
        assertThrows(
                IllegalArgumentException.class,
                () -> CadesTimestamp.apply(notCms, request -> fail()));
    }

    @Test
    void picksTheTestServiceOnlyForTheOteRegistry() {
        assertEquals(CadesTimestamp.TEST_TSA, CadesTimestamp.serviceFor("testepp.nic.kz"));
        assertEquals(CadesTimestamp.TEST_TSA, CadesTimestamp.serviceFor(" TESTEPP.nic.kz "));
        assertTrue(CadesTimestamp.testCertificates("testepp.nic.kz"));
        assertEquals(CadesTimestamp.PRODUCTION_TSA, CadesTimestamp.serviceFor("epp.nic.kz"));
        assertEquals(CadesTimestamp.PRODUCTION_TSA, CadesTimestamp.serviceFor(null));
    }

    private static byte[] fail() {
        throw new AssertionError("the TSA must not be called");
    }

    private static byte[] signatureBytes(int seed) {
        byte[] value = new byte[128];
        for (int i = 0; i < value.length; i++) value[i] = (byte) (seed * 31 + i * 7);
        return value;
    }

    /**
     * A detached CMS with GOST 2015 signers in the given order, all with the same certificate; the
     * signature values are not verified here.
     */
    private static String cms(List<byte[]> signatures, ASN1Set unsigned, boolean detached) {
        X509CertificateStructure certificate = certificate();
        ASN1EncodableVector signed = new ASN1EncodableVector();
        signed.add(new Attribute(CMSAttributes.contentType, new DERSet(CMSObjectIdentifiers.data)));
        signed.add(
                new Attribute(
                        CMSAttributes.messageDigest, new DERSet(new DEROctetString(new byte[64]))));
        ASN1EncodableVector signers = new ASN1EncodableVector();
        for (byte[] signature : signatures)
            signers.add(
                    new SignerInfo(
                            new SignerIdentifier(
                                    new IssuerAndSerialNumber(
                                            certificate.getIssuer(),
                                            certificate.getSerialNumber())),
                            new AlgorithmIdentifier(
                                    CadesTimestamp.GOST3411_2015_512, DERNull.INSTANCE),
                            new DERSet(signed),
                            new AlgorithmIdentifier(GOST_2015_512_SIGNATURE),
                            new DEROctetString(signature),
                            unsigned));
        ContentInfo content =
                new ContentInfo(
                        CMSObjectIdentifiers.data,
                        detached ? null : new DEROctetString("document".getBytes()));
        SignedData signedData =
                new SignedData(
                        new DERSet(
                                new AlgorithmIdentifier(
                                        CadesTimestamp.GOST3411_2015_512, DERNull.INSTANCE)),
                        content,
                        new DERSet(certificate),
                        null,
                        new BERSet(signers));
        try {
            return Base64.getEncoder()
                    .encodeToString(
                            encode(new ContentInfo(CMSObjectIdentifiers.signedData, signedData)));
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static X509CertificateStructure certificate() {
        V3TBSCertificateGenerator tbs = new V3TBSCertificateGenerator();
        tbs.setSerialNumber(new DERInteger(BigInteger.valueOf(0x303EEBDFL)));
        tbs.setIssuer(ISSUER);
        tbs.setSubject(
                name(
                        List.of(X509Name.CN, X509Name.SERIALNUMBER, X509Name.OU),
                        List.of("ТЕСТОВ ТЕСТ", "IIN123456789011", "BIN123456789021")));
        tbs.setStartDate(new Time(Date.from(Instant.parse("2026-05-08T07:10:15Z"))));
        tbs.setEndDate(new Time(Date.from(Instant.parse("2027-05-08T07:10:15Z"))));
        AlgorithmIdentifier algorithm = new AlgorithmIdentifier(GOST_2015_512_SIGNATURE);
        tbs.setSignature(algorithm);
        tbs.setSubjectPublicKeyInfo(
                new SubjectPublicKeyInfo(
                        new AlgorithmIdentifier(new DERObjectIdentifier("1.2.398.3.10.1.1.2.2")),
                        new byte[128]));
        ASN1EncodableVector certificate = new ASN1EncodableVector();
        certificate.add(tbs.generateTBSCertificate());
        certificate.add(algorithm);
        certificate.add(new DERBitString(new byte[128]));
        return X509CertificateStructure.getInstance(new DERSequence(certificate));
    }

    private static X509Name name(List<DERObjectIdentifier> types, List<String> values) {
        return new X509Name(new Vector<>(types), new Vector<>(values));
    }

    /**
     * Fake TSA: echoes nonce and imprint (or {@code imprint} when given) under {@code policy} (the
     * GOST 2015 policy when null). The token's own signature is not part of the client's checks.
     */
    private static byte[] tsa(
            byte[] der, List<TimeStampReq> requests, String policy, byte[] imprint)
            throws IOException {
        TimeStampReq request = TimeStampReq.getInstance(ASN1Object.fromByteArray(der));
        requests.add(request);
        MessageImprint messageImprint =
                imprint == null
                        ? request.getMessageImprint()
                        : new MessageImprint(
                                request.getMessageImprint().getHashAlgorithm(), imprint);
        TSTInfo info =
                new TSTInfo(
                        new DERObjectIdentifier(
                                policy == null ? CadesTimestamp.GOST2015_POLICY : policy),
                        messageImprint,
                        new DERInteger(BigInteger.TEN),
                        new DERGeneralizedTime(Date.from(GEN_TIME)),
                        null,
                        null,
                        request.getNonce(),
                        null,
                        null);
        SignedData token =
                new SignedData(
                        new DERSet(),
                        new ContentInfo(
                                PKCSObjectIdentifiers.id_ct_TSTInfo,
                                new DEROctetString(encode(info))),
                        null,
                        null,
                        new DERSet());
        return encode(
                new TimeStampResp(
                        new PKIStatusInfo(GRANTED),
                        new ContentInfo(CMSObjectIdentifiers.signedData, token)));
    }

    private static SignedData signedData(String base64) throws IOException {
        return SignedData.getInstance(
                ContentInfo.getInstance(
                                ASN1Object.fromByteArray(Base64.getDecoder().decode(base64)))
                        .getContent());
    }

    private static List<Attribute> timestamps(SignerInfo signer) {
        List<Attribute> found = new ArrayList<>();
        ASN1Set attributes = signer.getUnauthenticatedAttributes();
        for (int i = 0; i < attributes.size(); i++) {
            Attribute attribute = Attribute.getInstance(attributes.getObjectAt(i));
            if (PKCSObjectIdentifiers.id_aa_signatureTimeStampToken.equals(attribute.getAttrType()))
                found.add(attribute);
        }
        return found;
    }

    private static TSTInfo tstInfo(Attribute attribute) throws IOException {
        ContentInfo token = ContentInfo.getInstance(attribute.getAttrValues().getObjectAt(0));
        SignedData signed = SignedData.getInstance(token.getContent());
        return TSTInfo.getInstance(
                ASN1Object.fromByteArray(
                        ASN1OctetString.getInstance(signed.getEncapContentInfo().getContent())
                                .getOctets()));
    }

    private static byte[] encode(ASN1Encodable value) throws IOException {
        return value.getEncoded(ASN1Encodable.DER);
    }
}
