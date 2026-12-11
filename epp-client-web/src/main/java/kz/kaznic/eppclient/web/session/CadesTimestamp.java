package kz.kaznic.eppclient.web.session;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import kz.kaznic.eppclient.web.session.NcaLayerCms.Der;
import kz.kaznic.eppclient.web.session.NcaLayerCms.Malformed;

/**
 * Turns a detached CMS (CAdES-BES), such as NCALayer produces, into CAdES-T accepted by the .KZ
 * registry: the signature value of every signer is hashed with GOST 34.11-2015-512, an RFC 3161
 * timestamp under TSA policy {@value NcaLayerCms#GOST2015_TSA_POLICY} (TSA GOST 2015) is requested
 * and stored as the unsigned attribute id-aa-signatureTimeStampToken. An existing timestamp is
 * replaced.
 *
 * <p>NCALayer can only stamp with the policies of tsp.pki.gov.kz it chooses itself; the registry
 * rejects them for GOST 2015 keys ("TSP: Untrusted timestamp certificate chain"), which is why the
 * client stamps the signature. No private key is needed: unsigned attributes are outside the signed
 * data. The signature, the signed attributes and the certificates are copied byte for byte.
 *
 * <p>Only the JDK is used: the hash is {@link Streebog}, the structures are read with {@link
 * NcaLayerCms.Der} and written here. The token is bound to the request (policy, nonce, message
 * imprint); the TSA signature and certificate chain are verified by the registry.
 */
public final class CadesTimestamp {
    /** NCA RK test timestamp service, used with the OT&amp;E registry. */
    public static final URI TEST_TSA = URI.create("http://test.pki.gov.kz/tsp/");

    /** NCA RK production timestamp service. */
    public static final URI PRODUCTION_TSA = URI.create("http://tsp.pki.gov.kz/");

    /** GOST 34.11-2015 with a 512-bit digest (Streebog-512), in the NCA RK OID arc. */
    static final String GOST3411_2015_512 = "1.2.398.3.10.1.3.3";

    static final int MAX_RESPONSE_BYTES = 1024 * 1024;

    /** Whole exchange with the TSA, including the response body. */
    private static final Duration DEADLINE = Duration.ofSeconds(40);

    private static final String BAD_SIZE =
            "Сервис меток времени вернул пустой или слишком большой ответ";
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Sends a DER TimeStampReq and returns the DER TimeStampResp. */
    @FunctionalInterface
    interface Transport {
        byte[] exchange(byte[] request) throws IOException;
    }

    private CadesTimestamp() {}

    /**
     * Picks the timestamp service that matches the EPP server: the NCA test service for an OT&amp;E
     * (test) registry server, the production service otherwise. A host counts as a test server when
     * its first label starts with {@code test} or {@code ote}, or any of its labels is {@code test}
     * or {@code ote}.
     *
     * @param eppHost host name of the connected EPP server, may be null
     * @return TSA address
     */
    public static URI serviceFor(String eppHost) {
        return testServer(eppHost) ? TEST_TSA : PRODUCTION_TSA;
    }

    private static boolean testServer(String eppHost) {
        String host = eppHost == null ? "" : eppHost.trim().toLowerCase(Locale.ROOT);
        if (host.isEmpty()) return false;
        String[] labels = host.split("\\.");
        if (labels[0].startsWith("test") || labels[0].startsWith("ote")) return true;
        for (String label : labels) if (label.equals("test") || label.equals("ote")) return true;
        return false;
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
     * Requests the timestamp over HTTP and embeds it. Blocks for up to about 40 seconds per signer;
     * call it off the UI thread and off the EPP worker.
     *
     * @param base64Cms detached CMS signature in Base64 or as a PEM block
     * @param tsa timestamp service
     * @return the stamped signature and what the operator should see about it
     * @throws IOException if the service cannot be reached or answers with an error
     * @throws IllegalArgumentException if the signature or the token is not acceptable
     */
    public static NcaLayerCms.Result apply(String base64Cms, URI tsa) throws IOException {
        HttpClient http =
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(10))
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build();
        return apply(base64Cms, request -> post(http, tsa, request, DEADLINE));
    }

    static NcaLayerCms.Result apply(String base64Cms, Transport transport) throws IOException {
        byte[] der = NcaLayerCms.decode(base64Cms);
        byte[] stamped;
        try {
            stamped = stamp(der, transport);
        } catch (Malformed exception) {
            throw new IllegalArgumentException(
                    "Файл не является подписью CMS: " + exception.getMessage(), exception);
        }
        return NcaLayerCms.inspect(Base64.getEncoder().encodeToString(stamped));
    }

    /** Rebuilds the ContentInfo with a fresh token in every SignerInfo. */
    private static byte[] stamp(byte[] der, Transport transport) throws IOException {
        if (der.length == 0) throw new Malformed("пустые данные");
        Der contentInfo = Der.read(der, 0, der.length, 0).expect(Der.SEQUENCE);
        if (contentInfo.end() != der.length) throw new Malformed("лишние данные после структуры");
        Der contentType = NcaLayerCms.field(contentInfo.children(), 0);
        Der signedData = NcaLayerCms.signedData(contentInfo, "подпись");
        List<Der> fields = signedData.children();
        if (NcaLayerCms.field(fields, 2).expect(Der.SEQUENCE).children().size() > 1)
            throw new IllegalArgumentException(
                    "Подпись содержит документ; реестру нужна открепленная подпись (CMS Detached)");
        int signerInfos = -1;
        for (int i = 3; i < fields.size(); i++) if (fields.get(i).tag() == Der.SET) signerInfos = i;
        if (signerInfos < 0) throw new Malformed("нет SignerInfos");
        List<Der> signers = fields.get(signerInfos).children();
        if (signers.isEmpty()) throw new IllegalArgumentException("В подписи нет подписантов");

        ByteArrayOutputStream stampedSigners = new ByteArrayOutputStream();
        for (Der signer : signers) {
            signer.expect(Der.SEQUENCE);
            stampedSigners.writeBytes(
                    withToken(signer, requestToken(signature(signer), transport)));
        }
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        for (int i = 0; i < fields.size(); i++)
            body.writeBytes(
                    i == signerInfos
                            ? tlv(Der.SET, stampedSigners.toByteArray())
                            : fields.get(i).encoded());
        return tlv(
                Der.SEQUENCE,
                concat(
                        contentType.encoded(),
                        tlv(Der.CONTEXT_0, tlv(Der.SEQUENCE, body.toByteArray()))));
    }

    /** The signature value of a SignerInfo: the OCTET STRING after the signature algorithm. */
    private static byte[] signature(Der signer) {
        List<Der> parts = signer.children();
        // version, sid, digestAlgorithm, [0] signedAttrs?, signatureAlgorithm, signature, ...
        for (int i = 4; i < parts.size(); i++) {
            int tag = parts.get(i).tag();
            if (tag == Der.OCTET_STRING || tag == (Der.OCTET_STRING | 0x20))
                return parts.get(i).octets(0);
        }
        throw new Malformed("нет значения подписи");
    }

    /** Asks the TSA for a token over the GOST 34.11-2015-512 hash of the signature value. */
    private static byte[] requestToken(byte[] signature, Transport transport) throws IOException {
        byte[] digest = Streebog.digest512(signature);
        BigInteger nonce = new BigInteger(63, RANDOM);
        byte[] request =
                tlv(
                        Der.SEQUENCE,
                        concat(
                                tlv(Der.INTEGER, new byte[] {1}),
                                tlv(
                                        Der.SEQUENCE,
                                        concat(
                                                tlv(
                                                        Der.SEQUENCE,
                                                        concat(
                                                                oid(GOST3411_2015_512),
                                                                new byte[] {0x05, 0x00})),
                                                tlv(Der.OCTET_STRING, digest))),
                                oid(NcaLayerCms.GOST2015_TSA_POLICY),
                                tlv(Der.INTEGER, nonce.toByteArray()),
                                new byte[] {0x01, 0x01, (byte) 0xFF})); // certReq TRUE
        byte[] answer = transport.exchange(request);

        Der token;
        try {
            Der response = Der.read(answer, 0, answer.length, 0).expect(Der.SEQUENCE);
            if (response.end() != answer.length)
                throw new Malformed("лишние данные после структуры");
            List<Der> parts = response.children();
            List<Der> statusInfo = NcaLayerCms.field(parts, 0).expect(Der.SEQUENCE).children();
            byte[] statusOctets = NcaLayerCms.field(statusInfo, 0).expect(Der.INTEGER).content();
            int status = statusOctets.length == 0 ? -1 : new BigInteger(statusOctets).intValue();
            if ((status != 0 && status != 1) || parts.size() < 2)
                throw new IOException(
                        "Сервис меток времени отказал: статус "
                                + status
                                + statusText(statusInfo)
                                + " (политика "
                                + NcaLayerCms.GOST2015_TSA_POLICY
                                + ")");
            token = parts.get(1).expect(Der.SEQUENCE);
        } catch (Malformed exception) {
            throw new IOException(
                    "Сервис меток времени вернул не ответ RFC 3161: " + exception.getMessage(),
                    exception);
        }

        NcaLayerCms.TstInfo info;
        try {
            info = NcaLayerCms.tstInfo(token);
        } catch (Malformed exception) {
            throw new IOException(
                    "Метка времени от сервиса повреждена: " + exception.getMessage(), exception);
        }
        if (!NcaLayerCms.GOST2015_TSA_POLICY.equals(info.policy()))
            throw new IllegalArgumentException(
                    "Метка времени выдана по политике "
                            + info.policy()
                            + " вместо "
                            + NcaLayerCms.GOST2015_TSA_POLICY);
        if (!nonce.equals(info.nonce()))
            throw new IllegalArgumentException(
                    "Метка времени не относится к этому запросу (nonce)");
        if (!GOST3411_2015_512.equals(info.imprintAlgorithm())
                || !Arrays.equals(digest, info.imprint()))
            throw new IllegalArgumentException("Метка времени не покрывает значение подписи");
        return token.encoded();
    }

    /** Replaces any timestamp of the signer by {@code token}; signed parts stay untouched. */
    private static byte[] withToken(Der signer, byte[] token) {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        ByteArrayOutputStream unsigned = new ByteArrayOutputStream();
        for (Der part : signer.children()) {
            if (part.tag() != Der.CONTEXT_1) {
                body.writeBytes(part.encoded());
                continue;
            }
            for (Der attribute : part.children()) {
                Der type =
                        NcaLayerCms.field(attribute.expect(Der.SEQUENCE).children(), 0)
                                .expect(Der.OBJECT_IDENTIFIER);
                if (!NcaLayerCms.SIGNATURE_TIMESTAMP_TOKEN.equals(type.oid()))
                    unsigned.writeBytes(attribute.encoded());
            }
        }
        unsigned.writeBytes(
                tlv(
                        Der.SEQUENCE,
                        concat(oid(NcaLayerCms.SIGNATURE_TIMESTAMP_TOKEN), tlv(Der.SET, token))));
        body.writeBytes(tlv(Der.CONTEXT_1, unsigned.toByteArray()));
        return tlv(Der.SEQUENCE, body.toByteArray());
    }

    private static String statusText(List<Der> statusInfo) {
        if (statusInfo.size() < 2 || statusInfo.get(1).tag() != Der.SEQUENCE) return "";
        StringBuilder out = new StringBuilder();
        for (Der text : statusInfo.get(1).children()) {
            if (text.tag() != 0x0C) continue; // UTF8String
            out.append(out.isEmpty() ? ": " : "; ")
                    .append(new String(text.content(), StandardCharsets.UTF_8));
        }
        return out.toString();
    }

    /**
     * Posts one TimeStampReq. The request timeout only bounds the wait for the response headers, so
     * the whole exchange, body included, is limited by {@code deadline}; the body is read with a
     * hard limit of {@link #MAX_RESPONSE_BYTES} while it arrives.
     */
    static byte[] post(HttpClient http, URI tsa, byte[] request, Duration deadline)
            throws IOException {
        HttpRequest httpRequest =
                HttpRequest.newBuilder(tsa)
                        .timeout(Duration.ofSeconds(30))
                        .header("Content-Type", "application/timestamp-query")
                        .POST(HttpRequest.BodyPublishers.ofByteArray(request))
                        .build();
        // An error page is not read: only its status is reported.
        CompletableFuture<HttpResponse<byte[]>> pending =
                http.sendAsync(
                        httpRequest,
                        info ->
                                info.statusCode() == 200
                                        ? new BoundedBody()
                                        : HttpResponse.BodySubscribers.replacing(null));
        HttpResponse<byte[]> response;
        try {
            response = pending.get(deadline.toNanos(), TimeUnit.NANOSECONDS);
        } catch (TimeoutException exception) {
            pending.cancel(true);
            throw new IOException(
                    "Сервис меток времени не ответил за " + deadline.toSeconds() + " с", exception);
        } catch (InterruptedException exception) {
            pending.cancel(true);
            Thread.currentThread().interrupt();
            throw new IOException("Запрос метки времени прерван", exception);
        } catch (ExecutionException exception) {
            if (exception.getCause() instanceof IOException io) throw io;
            throw new IOException("Запрос метки времени не выполнен", exception.getCause());
        }
        if (response.statusCode() != 200)
            throw new IOException(
                    "Сервис меток времени " + tsa + " ответил HTTP " + response.statusCode());
        byte[] body = response.body();
        if (body == null || body.length == 0) throw new IOException(BAD_SIZE);
        return body;
    }

    /** Collects the body and fails as soon as it grows past {@link #MAX_RESPONSE_BYTES}. */
    private static final class BoundedBody implements HttpResponse.BodySubscriber<byte[]> {
        private final HttpResponse.BodySubscriber<byte[]> bytes =
                HttpResponse.BodySubscribers.ofByteArray();
        private Flow.Subscription subscription;
        private long received;
        private boolean failed;

        @Override
        public CompletionStage<byte[]> getBody() {
            return bytes.getBody();
        }

        @Override
        public void onSubscribe(Flow.Subscription subscription) {
            this.subscription = subscription;
            bytes.onSubscribe(subscription);
        }

        @Override
        public void onNext(List<ByteBuffer> items) {
            if (failed) return;
            for (ByteBuffer item : items) received += item.remaining();
            if (received > MAX_RESPONSE_BYTES) {
                failed = true;
                subscription.cancel();
                bytes.onError(new IOException(BAD_SIZE));
                return;
            }
            bytes.onNext(items);
        }

        @Override
        public void onError(Throwable error) {
            if (!failed) bytes.onError(error);
        }

        @Override
        public void onComplete() {
            if (!failed) bytes.onComplete();
        }
    }

    // --- DER writing -----------------------------------------------------------------------------

    static byte[] tlv(int tag, byte[] content) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(content.length + 6);
        out.write(tag);
        int length = content.length;
        if (length < 0x80) out.write(length);
        else {
            int octets = (32 - Integer.numberOfLeadingZeros(length) + 7) / 8;
            out.write(0x80 | octets);
            for (int i = octets - 1; i >= 0; i--) out.write(length >>> (8 * i));
        }
        out.writeBytes(content);
        return out.toByteArray();
    }

    static byte[] oid(String dotted) {
        String[] arcs = dotted.split("\\.");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        base128(
                out,
                new BigInteger(arcs[0])
                        .multiply(BigInteger.valueOf(40))
                        .add(new BigInteger(arcs[1])));
        for (int i = 2; i < arcs.length; i++) base128(out, new BigInteger(arcs[i]));
        return tlv(Der.OBJECT_IDENTIFIER, out.toByteArray());
    }

    private static void base128(ByteArrayOutputStream out, BigInteger value) {
        int groups = Math.max(1, (value.bitLength() + 6) / 7);
        for (int i = groups - 1; i >= 0; i--) {
            int group = value.shiftRight(7 * i).intValue() & 0x7F;
            out.write(i == 0 ? group : group | 0x80);
        }
    }

    private static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) out.writeBytes(part);
        return out.toByteArray();
    }
}
