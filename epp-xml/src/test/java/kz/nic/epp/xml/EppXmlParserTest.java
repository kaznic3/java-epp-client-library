package kz.nic.epp.xml;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EppXmlParserTest {
    private final EppXmlParser parser = new EppXmlParser();

    @Test
    void parsesGreetingAndCapabilities() throws Exception {
        EppMessage message = parser.parse("""
                <?xml version="1.0" encoding="UTF-8"?>
                <epp xmlns="urn:ietf:params:xml:ns:epp-1.0">
                  <greeting>
                    <svID>KZ Registry</svID>
                    <svDate>2026-06-01T00:00:00Z</svDate>
                    <svcMenu>
                      <version>1.0</version><lang>en</lang>
                      <objURI>urn:ietf:params:xml:ns:domain-1.0</objURI>
                      <svcExtension><extURI>urn:kaznic:params:xml:ns:contact-ext-1.0</extURI></svcExtension>
                    </svcMenu>
                  </greeting>
                </epp>
                """);

        assertTrue(message.isGreeting());
        assertEquals("KZ Registry", message.greeting().orElseThrow().serverId());
        assertEquals("urn:kaznic:params:xml:ns:contact-ext-1.0",
                message.greeting().orElseThrow().extensionUris().getFirst());
    }

    @Test
    void parsesResponseAndTransactionIds() throws Exception {
        EppMessage message = parser.parse("""
                <epp xmlns="urn:ietf:params:xml:ns:epp-1.0">
                  <response>
                    <result code="2306"><msg>Data management policy violation.</msg></result>
                    <msgQ count="2" id="42"><qDate>2026-06-01T00:00:00Z</qDate><msg>Queued</msg></msgQ>
                    <extension><custom:foo xmlns:custom="urn:custom"/></extension>
                    <trID><clTRID>ABC</clTRID><svTRID>XYZ</svTRID></trID>
                  </response>
                </epp>
                """);

        EppResponse response = message.response().orElseThrow();
        assertEquals(2306, response.result().code());
        assertEquals(2, response.messageQueue().count());
        assertEquals("ABC", response.transactionId().clientId());
        assertEquals(1, response.extensions().size());
    }

    @Test
    void rejectsDoctypeAndExternalEntity() {
        String xml = "<!DOCTYPE epp [<!ENTITY xxe SYSTEM 'file:///secret'>]>"
                + "<epp xmlns='urn:ietf:params:xml:ns:epp-1.0'><response><result code='1000'>"
                + "<msg>&xxe;</msg></result></response></epp>";
        assertThrows(EppXmlException.class, () -> parser.parse(xml));
    }

    @Test
    void rejectsWrongNamespaceAndMalformedResultCode() {
        assertThrows(EppXmlException.class, () -> parser.parse(
                "<epp xmlns='urn:example:epp'><response><result code='1000'><msg>ok</msg></result></response></epp>"));
        assertThrows(EppXmlException.class, () -> parser.parse(
                "<epp xmlns='urn:ietf:params:xml:ns:epp-1.0'><response>"
                        + "<result code='oops'><msg>bad</msg></result></response></epp>"));
    }
}
