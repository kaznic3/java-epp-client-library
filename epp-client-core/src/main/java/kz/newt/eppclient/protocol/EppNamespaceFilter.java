package kz.newt.eppclient.protocol;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import kz.newt.eppclient.EppCapabilities;
import kz.newt.eppclient.EppNamespaces;
import kz.newt.eppclient.EppXml;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.AttributesImpl;
import org.xml.sax.helpers.XMLFilterImpl;

/**
 * Переписывает пространства имён между каноническим видом, зашитым в аннотации JAXB, и точным
 * видом, который объявил сервер, и назначает читаемые префиксы.
 *
 * <p>{@link XMLFilterImpl} одновременно является {@code XMLReader} и {@code ContentHandler},
 * поэтому один класс работает в обе стороны: при выводе — как приёмник событий маршаллера, при
 * разборе — как источник событий для unmarshaller.
 */
final class EppNamespaceFilter extends XMLFilterImpl {

    /** Префиксы зафиксированы: XML команд читают люди — в журнале и в консоли. */
    private static final Map<String, String> PREFIXES = prefixes();

    private final Map<String, String> uris;
    private final boolean assignPrefixes;
    private final Deque<String> mappedPrefixes = new ArrayDeque<>();

    private EppNamespaceFilter(Map<String, String> uris, boolean assignPrefixes) {
        this.uris = uris;
        this.assignPrefixes = assignPrefixes;
    }

    /** Канонический URI -> объявленный сервером; заодно расставляет префиксы. */
    static EppNamespaceFilter forWriting(EppNamespaces namespaces) {
        Map<String, String> values = new LinkedHashMap<>();
        namespaces
                .asMap()
                .forEach(
                        (canonical, exact) -> {
                            if (!canonical.equals(exact)) values.put(canonical, exact);
                        });
        return new EppNamespaceFilter(Map.copyOf(values), true);
    }

    /**
     * Объявленный сервером URI -> канонический. Учитываются и согласованные значения, и все
     * известные алиасы: ответ может прийти до того, как сессия что-то согласовала.
     */
    static EppNamespaceFilter forReading(EppNamespaces namespaces) {
        Map<String, String> values = new LinkedHashMap<>();
        EppCapabilities.knownExtensionAliases()
                .forEach(
                        (canonical, aliases) ->
                                aliases.forEach(
                                        alias -> {
                                            if (!alias.equals(canonical)) {
                                                values.put(alias, canonical);
                                            }
                                        }));
        namespaces
                .asMap()
                .forEach(
                        (canonical, exact) -> {
                            if (!canonical.equals(exact)) values.put(exact, canonical);
                        });
        return new EppNamespaceFilter(Map.copyOf(values), false);
    }

    @Override
    public void startPrefixMapping(String prefix, String uri) throws SAXException {
        String outgoing = assignPrefixes ? PREFIXES.getOrDefault(uri, prefix) : prefix;
        mappedPrefixes.push(outgoing);
        super.startPrefixMapping(outgoing, rewrite(uri));
    }

    @Override
    public void endPrefixMapping(String prefix) throws SAXException {
        // SAX передаёт только префикс, поэтому подменённое значение берётся из стека.
        super.endPrefixMapping(mappedPrefixes.isEmpty() ? prefix : mappedPrefixes.pop());
    }

    @Override
    public void startElement(String uri, String localName, String qName, Attributes attributes)
            throws SAXException {
        super.startElement(
                rewrite(uri), localName, qualify(uri, localName, qName), rewrite(attributes));
    }

    @Override
    public void endElement(String uri, String localName, String qName) throws SAXException {
        super.endElement(rewrite(uri), localName, qualify(uri, localName, qName));
    }

    private String rewrite(String uri) {
        return uri == null ? null : uris.getOrDefault(uri, uri);
    }

    private String qualify(String uri, String localName, String qName) {
        if (!assignPrefixes) return qName;
        String prefix = PREFIXES.get(uri);
        if (prefix == null) return qName;
        return prefix.isEmpty() ? localName : prefix + ':' + localName;
    }

    private Attributes rewrite(Attributes attributes) {
        AttributesImpl result = new AttributesImpl();
        for (int index = 0; index < attributes.getLength(); index++) {
            result.addAttribute(
                    rewrite(attributes.getURI(index)),
                    attributes.getLocalName(index),
                    attributes.getQName(index),
                    attributes.getType(index),
                    attributes.getValue(index));
        }
        return result;
    }

    private static Map<String, String> prefixes() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put(EppXml.EPP_URI, "");
        values.put("urn:ietf:params:xml:ns:eppcom-1.0", "eppcom");
        values.put(EppXml.CONTACT_URI, "contact");
        values.put(EppXml.DOMAIN_URI, "domain");
        values.put(EppXml.HOST_URI, "host");
        values.put(EppXml.CONTACT_EXTENSION_URI, "contact-ext");
        values.put(EppXml.SERVER_LOCATION_EXTENSION_URI, "srvloc");
        values.put(EppXml.KZ_LAW_EXTENSION_2_URI, "kz-law-ext");
        values.put(EppXml.ACCOUNT_EXTENSION_URI, "account");
        values.put(EppXml.RGP_EXTENSION_URI, "rgp");
        values.put(EppXml.DNSSEC_EXTENSION_URI, "secDNS");
        return Map.copyOf(values);
    }
}
