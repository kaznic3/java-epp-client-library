package kz.kaznic.eppclient.web.session;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.security.auth.x500.X500Principal;

/**
 * Checks a CAdES-T signature before it goes to the .KZ registry and extracts what the operator
 * should see about it. NCALayer signs with the registrant's key; {@link CadesTimestamp} then adds
 * the GOST 2015 timestamp. The signature is passed on byte for byte.
 *
 * <p>Checked here: the input is a CMS SignedData, it is detached (the registry rejects a signature
 * that carries the document), it has signers, and every signer carries an
 * id-aa-signatureTimeStampToken whose TSTInfo has a policy and a time. Not checked: the signature
 * itself, the TSA signature and the certificate chains; the registry verifies them. Only the JDK is
 * used: a small DER reader walks the structures and certificates are read with {@link
 * CertificateFactory}.
 */
public final class NcaLayerCms {
    /** TSA policy of the NCA RK GOST 34.10-2015 timestamp service. */
    public static final String GOST2015_TSA_POLICY = "1.2.398.3.3.2.6.4";

    static final String SIGNED_DATA = "1.2.840.113549.1.7.2";
    static final String SIGNATURE_TIMESTAMP_TOKEN = "1.2.840.113549.1.9.16.2.14";
    static final String TST_INFO = "1.2.840.113549.1.9.16.1.4";

    private static final String COMMON_NAME = "2.5.4.3";
    private static final String SERIAL_NUMBER = "2.5.4.5";
    private static final String ORGANIZATIONAL_UNIT = "2.5.4.11";

    private static final Pattern GENERALIZED_TIME =
            Pattern.compile("(\\d{14})(?:[.,](\\d{1,9}))?Z");

    /**
     * The signature and what the operator should see about it.
     *
     * @param base64Cms the CMS in Base64 as NCALayer produced it, ready for
     *     kz-law-ext:signatureValue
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
            Instant notAfter) {

        /**
         * Whether the timestamp was issued under the GOST 2015 policy the registry expects for GOST
         * 34.10-2015 keys.
         *
         * @return true for policy {@value #GOST2015_TSA_POLICY}
         */
        public boolean gost2015Policy() {
            return GOST2015_TSA_POLICY.equals(policy);
        }
    }

    private NcaLayerCms() {}

    /**
     * Checks a CAdES-T signature and describes it.
     *
     * @param base64Cms the CMS in Base64; a PEM armor and whitespace are allowed
     * @return the signature in plain Base64 and what the operator should see about it
     * @throws IllegalArgumentException with a message for the operator if the CMS is not a detached
     *     signature with a timestamp for every signer
     */
    public static Result inspect(String base64Cms) {
        byte[] der = decode(base64Cms);
        try {
            return inspect(der);
        } catch (Malformed exception) {
            throw new IllegalArgumentException(
                    "Файл не является подписью CMS: " + exception.getMessage(), exception);
        }
    }

    /** Base64 or a PEM block, as NCALayer returns it, to DER. */
    static byte[] decode(String base64Cms) {
        try {
            return Base64.getDecoder()
                    .decode(
                            base64Cms
                                    .replaceAll("-----(BEGIN|END) [A-Z0-9 ]+-----", "")
                                    .replaceAll("\\s", ""));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Подпись не в формате Base64", exception);
        }
    }

    private static Result inspect(byte[] der) {
        if (der.length == 0) throw new Malformed("пустые данные");
        Der contentInfo = Der.read(der, 0, der.length, 0).expect(Der.SEQUENCE);
        if (contentInfo.end() != der.length) throw new Malformed("лишние данные после структуры");
        Der signedData = signedData(contentInfo, "подпись");
        List<Der> fields = signedData.children();

        List<Der> encapsulated = field(fields, 2).expect(Der.SEQUENCE).children();
        if (encapsulated.size() > 1)
            throw new IllegalArgumentException(
                    "Подпись содержит документ; реестру нужна открепленная подпись (CMS Detached)");

        List<X509Certificate> certificates = new ArrayList<>();
        Der signerInfos = null;
        for (int i = 3; i < fields.size(); i++) {
            Der element = fields.get(i);
            if (element.tag() == Der.CONTEXT_0) certificates.addAll(certificates(element));
            else if (element.tag() == Der.SET) signerInfos = element;
        }
        if (signerInfos == null) throw new Malformed("нет SignerInfos");
        List<Der> signers = signerInfos.children();
        if (signers.isEmpty()) throw new IllegalArgumentException("В подписи нет подписантов");

        Der first = signers.getFirst().expect(Der.SEQUENCE);
        TstInfo stamp = null;
        for (int i = 0; i < signers.size(); i++) {
            TstInfo signerStamp = timestamp(signers.get(i).expect(Der.SEQUENCE));
            if (signerStamp == null)
                throw new IllegalArgumentException(
                        "В подписи нет метки времени"
                                + (signers.size() > 1 ? " (подписант " + (i + 1) + ")" : ""));
            if (stamp == null) stamp = signerStamp;
        }

        X509Certificate certificate = signerCertificate(first, certificates);
        byte[] name =
                certificate == null ? null : certificate.getSubjectX500Principal().getEncoded();
        List<Der> subject = name == null ? List.of() : Der.read(name, 0, name.length, 0).children();
        return new Result(
                Base64.getEncoder().encodeToString(der),
                stamp.time(),
                stamp.policy(),
                attribute(subject, COMMON_NAME),
                identity(
                        attribute(subject, SERIAL_NUMBER), attribute(subject, ORGANIZATIONAL_UNIT)),
                certificate == null ? null : certificate.getNotAfter().toInstant());
    }

    /**
     * The fields of a TSTInfo the client checks.
     *
     * @param policy TSA policy
     * @param imprintAlgorithm hash algorithm of the message imprint
     * @param imprint hashed message
     * @param nonce nonce of the request, or null
     * @param time genTime
     */
    record TstInfo(
            String policy,
            String imprintAlgorithm,
            byte[] imprint,
            BigInteger nonce,
            Instant time) {}

    /** The SignedData of a ContentInfo, which must have the signedData content type. */
    static Der signedData(Der contentInfo, String what) {
        List<Der> parts = contentInfo.children();
        if (!SIGNED_DATA.equals(field(parts, 0).expect(Der.OBJECT_IDENTIFIER).oid()))
            throw new Malformed(what + " не является CMS SignedData");
        List<Der> explicit = field(parts, 1).expect(Der.CONTEXT_0).children();
        return field(explicit, 0).expect(Der.SEQUENCE);
    }

    /** The certificates of a SignedData; other certificate choices are skipped. */
    private static List<X509Certificate> certificates(Der set) {
        List<X509Certificate> out = new ArrayList<>();
        CertificateFactory factory;
        try {
            factory = CertificateFactory.getInstance("X.509");
        } catch (CertificateException exception) {
            throw new IllegalStateException("X.509 is missing from the JDK", exception);
        }
        for (Der element : set.children()) {
            if (element.tag() != Der.SEQUENCE) continue;
            try {
                out.add(
                        (X509Certificate)
                                factory.generateCertificate(
                                        new ByteArrayInputStream(element.encoded())));
            } catch (CertificateException | RuntimeException ignored) {
                // A certificate the JDK cannot read only costs the signer details.
            }
        }
        return out;
    }

    /** The signature timestamp of a SignerInfo, or null when it has none. */
    private static TstInfo timestamp(Der signerInfo) {
        List<Der> fields = signerInfo.children();
        for (int i = 4; i < fields.size(); i++) {
            if (fields.get(i).tag() != Der.CONTEXT_1) continue;
            for (Der attribute : fields.get(i).children()) {
                List<Der> parts = attribute.expect(Der.SEQUENCE).children();
                if (!SIGNATURE_TIMESTAMP_TOKEN.equals(
                        field(parts, 0).expect(Der.OBJECT_IDENTIFIER).oid())) continue;
                List<Der> values = field(parts, 1).expect(Der.SET).children();
                return tstInfo(field(values, 0).expect(Der.SEQUENCE));
            }
        }
        return null;
    }

    /** Reads the TSTInfo of a timestamp token (a CMS SignedData over id-ct-TSTInfo). */
    static TstInfo tstInfo(Der token) {
        List<Der> fields = signedData(token, "метка времени").children();
        List<Der> encapsulated = field(fields, 2).expect(Der.SEQUENCE).children();
        if (!TST_INFO.equals(field(encapsulated, 0).expect(Der.OBJECT_IDENTIFIER).oid()))
            throw new Malformed("метка времени не содержит TSTInfo");
        List<Der> explicit = field(encapsulated, 1).expect(Der.CONTEXT_0).children();
        byte[] content = field(explicit, 0).octets(0);
        Der info = Der.read(content, 0, content.length, 0).expect(Der.SEQUENCE);
        if (info.end() != content.length) throw new Malformed("лишние данные в TSTInfo");
        List<Der> parts = info.children();
        String policy = field(parts, 1).expect(Der.OBJECT_IDENTIFIER).oid();
        List<Der> imprint = field(parts, 2).expect(Der.SEQUENCE).children();
        String algorithm =
                field(field(imprint, 0).expect(Der.SEQUENCE).children(), 0)
                        .expect(Der.OBJECT_IDENTIFIER)
                        .oid();
        byte[] hashed = field(imprint, 1).expect(Der.OCTET_STRING).content();
        Instant time = generalizedTime(field(parts, 4).expect(Der.GENERALIZED_TIME));
        // accuracy, ordering, nonce, tsa and extensions are optional; nonce is the only INTEGER.
        BigInteger nonce = null;
        for (int i = 5; i < parts.size() && nonce == null; i++) {
            Der part = parts.get(i);
            if (part.tag() == Der.INTEGER && part.contentEnd() > part.contentStart())
                nonce = new BigInteger(part.content());
        }
        return new TstInfo(policy, algorithm, hashed, nonce, time);
    }

    private static Instant generalizedTime(Der value) {
        String text = new String(value.content(), StandardCharsets.US_ASCII);
        Matcher matcher = GENERALIZED_TIME.matcher(text);
        if (!matcher.matches()) throw new Malformed("время метки не в формате UTC: " + text);
        try {
            LocalDateTime time =
                    LocalDateTime.parse(
                            matcher.group(1), DateTimeFormatter.ofPattern("uuuuMMddHHmmss"));
            String fraction = matcher.group(2);
            if (fraction != null)
                time = time.withNano(Integer.parseInt((fraction + "00000000").substring(0, 9)));
            return time.toInstant(ZoneOffset.UTC);
        } catch (DateTimeException exception) {
            throw new Malformed("время метки не разобрано: " + text);
        }
    }

    /** The certificate of the signer: by issuer and serial number, else the first one. */
    private static X509Certificate signerCertificate(
            Der signerInfo, List<X509Certificate> certificates) {
        if (certificates.isEmpty()) return null;
        Der sid = field(signerInfo.children(), 1);
        if (sid.tag() != Der.SEQUENCE) return certificates.getFirst();
        List<Der> parts = sid.children();
        X500Principal issuer;
        try {
            issuer = new X500Principal(field(parts, 0).expect(Der.SEQUENCE).encoded());
        } catch (IllegalArgumentException exception) {
            return null;
        }
        byte[] serialOctets = field(parts, 1).expect(Der.INTEGER).content();
        if (serialOctets.length == 0) throw new Malformed("пустой серийный номер подписанта");
        BigInteger serial = new BigInteger(serialOctets);
        for (X509Certificate certificate : certificates) {
            if (serial.equals(certificate.getSerialNumber())
                    && issuer.equals(certificate.getIssuerX500Principal())) return certificate;
        }
        return null;
    }

    /** First value of an attribute in the RDNs of a Name, or empty. */
    private static String attribute(List<Der> rdns, String type) {
        for (Der rdn : rdns) {
            for (Der pair : rdn.children()) {
                List<Der> parts = pair.children();
                if (parts.size() == 2
                        && parts.get(0).tag() == Der.OBJECT_IDENTIFIER
                        && type.equals(parts.get(0).oid())) return text(parts.get(1));
            }
        }
        return "";
    }

    private static String text(Der value) {
        Charset charset =
                switch (value.tag()) {
                    case 0x0C -> StandardCharsets.UTF_8; // UTF8String
                    case 0x1E -> StandardCharsets.UTF_16BE; // BMPString
                    case 0x1C -> Charset.forName("UTF-32BE"); // UniversalString
                    case 0x14 -> StandardCharsets.ISO_8859_1; // TeletexString
                    default -> StandardCharsets.US_ASCII; // Printable, IA5, Numeric, Visible
                };
        return new String(value.content(), charset).trim();
    }

    private static String identity(String serialNumber, String unit) {
        StringBuilder out = new StringBuilder();
        if (serialNumber.startsWith("IIN")) out.append("ИИН ").append(serialNumber.substring(3));
        if (unit.startsWith("BIN"))
            out.append(out.isEmpty() ? "" : ", ").append("БИН ").append(unit.substring(3));
        return out.toString();
    }

    static Der field(List<Der> fields, int index) {
        if (index >= fields.size()) throw new Malformed("структура короче ожидаемой");
        return fields.get(index);
    }

    /** A structural defect of the DER input; reported to the operator in one message. */
    static final class Malformed extends RuntimeException {
        Malformed(String message) {
            super(message);
        }
    }

    /**
     * One TLV of a BER/DER encoding: low tag numbers, definite lengths up to 2^31 and, for
     * constructed values, the indefinite length that some encoders use.
     *
     * @param data the whole input
     * @param tag the identifier octet
     * @param start offset of the identifier octet
     * @param contentStart offset of the first content octet
     * @param contentEnd offset after the last content octet (before an end-of-contents marker)
     * @param end offset after the whole TLV
     */
    record Der(byte[] data, int tag, int start, int contentStart, int contentEnd, int end) {
        static final int INTEGER = 0x02;
        static final int OCTET_STRING = 0x04;
        static final int OBJECT_IDENTIFIER = 0x06;
        static final int GENERALIZED_TIME = 0x18;
        static final int SEQUENCE = 0x30;
        static final int SET = 0x31;
        static final int CONTEXT_0 = 0xA0;
        static final int CONTEXT_1 = 0xA1;

        private static final int MAX_DEPTH = 64;

        static Der read(byte[] data, int offset, int limit, int depth) {
            if (depth > MAX_DEPTH) throw new Malformed("слишком глубокая вложенность");
            if (offset + 2 > limit) throw new Malformed("данные обрываются");
            int tag = data[offset] & 0xFF;
            if ((tag & 0x1F) == 0x1F) throw new Malformed("неподдерживаемый тег");
            int first = data[offset + 1] & 0xFF;
            int position = offset + 2;
            if (first == 0x80) {
                if ((tag & 0x20) == 0) throw new Malformed("неопределённая длина у простого типа");
                while (true) {
                    if (position + 2 <= limit && data[position] == 0 && data[position + 1] == 0)
                        return new Der(data, tag, offset, offset + 2, position, position + 2);
                    position = read(data, position, limit, depth + 1).end();
                }
            }
            long length = first;
            if (first > 0x80) {
                int octets = first & 0x7F;
                if (octets > 4 || position + octets > limit) throw new Malformed("неверная длина");
                length = 0;
                for (int i = 0; i < octets; i++) length = (length << 8) | (data[position++] & 0xFF);
            }
            if (length > limit - position) throw new Malformed("данные обрываются");
            int end = position + (int) length;
            return new Der(data, tag, offset, position, end, end);
        }

        Der expect(int expected) {
            if (tag != expected)
                throw new Malformed(
                        String.format(
                                "ожидался тег 0x%02X, найден 0x%02X в позиции %d",
                                expected, tag, start));
            return this;
        }

        boolean constructed() {
            return (tag & 0x20) != 0;
        }

        List<Der> children() {
            if (!constructed()) throw new Malformed("ожидалась составная структура");
            List<Der> out = new ArrayList<>();
            int position = contentStart;
            while (position < contentEnd) {
                Der child = read(data, position, contentEnd, 1);
                out.add(child);
                position = child.end();
            }
            return out;
        }

        byte[] content() {
            return Arrays.copyOfRange(data, contentStart, contentEnd);
        }

        byte[] encoded() {
            return Arrays.copyOfRange(data, start, end);
        }

        /** Content of an OCTET STRING, also in the constructed (segmented) BER form. */
        byte[] octets(int depth) {
            if (depth > MAX_DEPTH) throw new Malformed("слишком глубокая вложенность");
            if (tag == OCTET_STRING) return content();
            if (tag != (OCTET_STRING | 0x20))
                throw new Malformed(
                        String.format("ожидалась OCTET STRING, найден тег 0x%02X", tag));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            for (Der part : children()) out.writeBytes(part.octets(depth + 1));
            return out.toByteArray();
        }

        String oid() {
            if (tag != OBJECT_IDENTIFIER || contentEnd == contentStart)
                throw new Malformed("ожидался идентификатор объекта");
            StringBuilder out = new StringBuilder();
            BigInteger arc = BigInteger.ZERO;
            boolean firstArc = true;
            for (int i = contentStart; i < contentEnd; i++) {
                int octet = data[i] & 0xFF;
                arc = arc.shiftLeft(7).or(BigInteger.valueOf(octet & 0x7F));
                if ((octet & 0x80) != 0) {
                    if (i == contentEnd - 1)
                        throw new Malformed("идентификатор объекта обрывается");
                    continue;
                }
                if (firstArc) {
                    int root = arc.compareTo(BigInteger.valueOf(80)) >= 0 ? 2 : arc.intValue() / 40;
                    out.append(root)
                            .append('.')
                            .append(arc.subtract(BigInteger.valueOf(40L * root)));
                    firstArc = false;
                } else out.append('.').append(arc);
                arc = BigInteger.ZERO;
            }
            return out.toString();
        }
    }
}
