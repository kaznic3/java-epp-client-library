package kz.newt.eppclient;

import static kz.newt.eppclient.protocol.EppDomSupport.child;
import static kz.newt.eppclient.protocol.EppDomSupport.outerXml;
import static kz.newt.eppclient.protocol.EppDomSupport.parse;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Канонические пространства имён EPP и KazNIC плюс несколько операций над готовым XML.
 *
 * <p>Формирование запросов и разбор ответов живут в кодеках ({@link
 * kz.newt.eppclient.protocol.EppMessageCodec}) и построены на JAXB. Здесь остаётся то, что работает
 * с уже сформированным документом и не зависит от версии спецификации: скрытие секретов в журнале и
 * проверка кадра экспертного режима.
 */
public final class EppXml {
    private static final int MAX_RAW_COMMAND_BYTES = 1024 * 1024;
    public static final String EPP_URI = "urn:ietf:params:xml:ns:epp-1.0";
    public static final String CONTACT_URI = "urn:ietf:params:xml:ns:contact-1.0";
    public static final String DOMAIN_URI = "urn:ietf:params:xml:ns:domain-1.0";
    public static final String HOST_URI = "urn:ietf:params:xml:ns:host-1.0";
    public static final String CONTACT_EXTENSION_URI = "urn:kaznic:params:xml:ns:contact-ext-1.0";
    public static final String SERVER_LOCATION_EXTENSION_URI =
            "urn:kaznic:params:xml:ns:srvloc-1.0";
    public static final String KZ_LAW_EXTENSION_2_URI = "urn:kaznic:params:xml:ns:kz-law-ext-2.0";
    public static final String ACCOUNT_EXTENSION_URI = "urn:kaznic:params:xml:ns:account-1.0";
    public static final String RGP_EXTENSION_URI = "urn:ietf:params:xml:ns:rgp-1.0";
    public static final String DNSSEC_EXTENSION_URI = "urn:ietf:params:xml:ns:secDNS-1.1";

    /**
     * externalIdValue содержит ИИН/БИН — персональный идентификатор, скрываемый наравне с паролями.
     */
    private static final List<String> SECRET_ELEMENTS =
            List.of("pw", "password", "signatureValue", "publicKey", "digest", "externalIdValue");

    /** Запасной путь для фрагментов, которые не разбираются как самостоятельный документ. */
    private static final Pattern SECRET_TEXT = secretPattern();

    private EppXml() {}

    /** Validates an expert-mode XML frame without executing it. */
    public static void validateRawCommand(String xml) {
        Objects.requireNonNull(xml, "xml");
        if (xml.getBytes(StandardCharsets.UTF_8).length > MAX_RAW_COMMAND_BYTES) {
            throw new IllegalArgumentException("Raw EPP XML must not exceed 1 MiB");
        }
        Document document = parse(xml);
        Element root = document.getDocumentElement();
        if (root == null
                || !"epp".equals(root.getLocalName())
                || !EPP_URI.equals(root.getNamespaceURI())) {
            throw new IllegalArgumentException("Raw XML must have an EPP 1.0 <epp> root element");
        }
        Element command = child(root, "command");
        if (command == null) {
            throw new IllegalArgumentException("Expert mode accepts only an EPP <command> frame");
        }
        if (child(command, "login") != null || child(command, "logout") != null) {
            throw new IllegalArgumentException(
                    "Login and logout are controlled by the application session");
        }
    }

    public static String redactSecrets(String xml) {
        if (xml == null || xml.isBlank()) return xml;
        try {
            Document document = parse(xml);
            for (String localName : SECRET_ELEMENTS) {
                NodeList nodes = document.getElementsByTagNameNS("*", localName);
                // Список живой: правка узла сбрасывает его кэш, поэтому сначала снимок.
                List<Node> secrets = new ArrayList<>(nodes.getLength());
                for (int index = 0; index < nodes.getLength(); index++) {
                    secrets.add(nodes.item(index));
                }
                for (Node secret : secrets) secret.setTextContent("***");
            }
            return outerXml(document);
        } catch (IllegalArgumentException exception) {
            return SECRET_TEXT.matcher(xml).replaceAll("$1***$2");
        }
    }

    /** Имена секретных элементов задаются один раз: DOM-путь и запасной regex берут один список. */
    private static Pattern secretPattern() {
        String names = String.join("|", SECRET_ELEMENTS);
        return Pattern.compile(
                "(?is)(<(?:[\\w.-]+:)?(?:"
                        + names
                        + ")\\b[^>]*>).*?(</(?:[\\w.-]+:)?(?:"
                        + names
                        + ")>)");
    }
}
