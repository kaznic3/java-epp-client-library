package kz.newt.eppclient.xml;

import java.util.LinkedHashSet;
import java.util.Set;
import kz.newt.eppclient.EppClientException;
import kz.newt.eppclient.profile.EppGreeting;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

public final class GreetingParser {
    private GreetingParser() {}

    public static EppGreeting parse(String xml) throws EppClientException {
        try {
            Document document = SecureXml.parse(xml);
            if (document.getElementsByTagNameNS(ContactWire.EPP, "greeting").getLength() == 0) {
                throw new EppClientException("Server did not send an EPP greeting");
            }
            return new EppGreeting(
                    first(document, "svID"),
                    values(document, "version"),
                    values(document, "lang"),
                    values(document, "objURI"),
                    values(document, "extURI"));
        } catch (EppClientException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new EppClientException("Cannot parse EPP greeting", exception);
        }
    }

    private static String first(Document document, String localName) {
        NodeList nodes = document.getElementsByTagNameNS("*", localName);
        return nodes.getLength() == 0 ? "" : nodes.item(0).getTextContent().trim();
    }

    private static Set<String> values(Document document, String localName) {
        NodeList nodes = document.getElementsByTagNameNS("*", localName);
        Set<String> values = new LinkedHashSet<>();
        for (int index = 0; index < nodes.getLength(); index++) {
            String value = nodes.item(index).getTextContent().trim();
            if (!value.isEmpty()) values.add(value);
        }
        return Set.copyOf(values);
    }
}
