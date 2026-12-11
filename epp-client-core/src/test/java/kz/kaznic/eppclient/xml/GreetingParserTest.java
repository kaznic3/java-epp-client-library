package kz.kaznic.eppclient.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Set;
import kz.kaznic.eppclient.EppClientException;
import kz.kaznic.eppclient.profile.EppGreeting;
import org.junit.jupiter.api.Test;

/** Server capabilities come from the greeting; anything else is a clear failure. */
class GreetingParserTest {
    static final String GREETING =
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                    + "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><greeting>"
                    + "<svID>Example Registry</svID><svDate>2026-11-20T00:00:00Z</svDate>"
                    + "<svcMenu><version> 1.0 </version><lang>en</lang><lang>kk</lang>"
                    + "<objURI>urn:ietf:params:xml:ns:domain-1.0</objURI>"
                    + "<objURI>urn:ietf:params:xml:ns:contact-1.0</objURI>"
                    + "<svcExtension><extURI>urn:ietf:params:xml:ns:secDNS-1.1</extURI>"
                    + "<extURI>  </extURI></svcExtension>"
                    + "</svcMenu><dcp><access><all/></access><statement><purpose><admin/>"
                    + "</purpose><recipient><ours/></recipient><retention><stated/></retention>"
                    + "</statement></dcp></greeting></epp>";

    @Test
    void greetingCapabilitiesAreParsedAndTrimmed() throws EppClientException {
        EppGreeting greeting = GreetingParser.parse(GREETING);

        assertEquals("Example Registry", greeting.serverId());
        assertEquals(Set.of("1.0"), greeting.versions());
        assertEquals(Set.of("en", "kk"), greeting.languages());
        assertEquals(Set.of(DomainWire.DOMAIN, ContactWire.CONTACT), greeting.objectUris());
        assertEquals(Set.of(StandardExtensions.SEC_DNS), greeting.extensionUris());
        assertEquals(
                List.of(ContactWire.CONTACT, DomainWire.DOMAIN), EppObjectUris.supported(greeting));
        assertEquals(List.of(StandardExtensions.SEC_DNS), StandardExtensions.advertised(greeting));
    }

    @Test
    void greetingWithoutExtensionsHasAnEmptyExtensionSet() throws EppClientException {
        String xml = GREETING.replaceAll("<svcExtension>.*</svcExtension>", "");

        assertEquals(Set.of(), GreetingParser.parse(xml).extensionUris());
    }

    @Test
    void resultInsteadOfAGreetingIsReported() {
        String xml =
                ResponseDecodingTest.response(
                        "<result code=\"2502\"><msg> Session limit exceeded </msg></result>");

        EppClientException failure =
                assertThrows(EppClientException.class, () -> GreetingParser.parse(xml));

        assertEquals(
                "Server answered with result 2502 Session limit exceeded instead of a greeting",
                failure.getMessage());
    }

    @Test
    void greetingWithoutVersionsOrLanguagesIsRejected() {
        String noLanguage = GREETING.replace("<lang>en</lang><lang>kk</lang>", "");

        EppClientException failure =
                assertThrows(EppClientException.class, () -> GreetingParser.parse(noLanguage));

        assertEquals("Greeting has no EPP versions or languages", failure.getMessage());
    }

    @Test
    void otherDocumentsAreNotGreetings() {
        assertThrows(
                EppClientException.class,
                () -> GreetingParser.parse("<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"/>"));
        assertThrows(EppClientException.class, () -> GreetingParser.parse("<greeting/>"));
        assertThrows(EppClientException.class, () -> GreetingParser.parse("<<<"));
    }

    @Test
    void greetingWithADoctypeIsRefused() {
        String xml = GREETING.replace("?><epp", "?><!DOCTYPE epp [<!ENTITY e \"x\">]><epp");

        assertThrows(EppClientException.class, () -> GreetingParser.parse(xml));
    }

    @Test
    void objectUrisAreMappedFromOperations() {
        assertEquals(DomainWire.DOMAIN, EppObjectUris.forOperation("domain:create"));
        assertEquals(ContactWire.CONTACT, EppObjectUris.forOperation("contact:info"));
        assertEquals(HostWire.HOST, EppObjectUris.forOperation("host:check"));
        assertEquals(null, EppObjectUris.forOperation("session:poll"));
    }
}
