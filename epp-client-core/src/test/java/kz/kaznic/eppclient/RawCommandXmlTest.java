package kz.kaznic.eppclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import kz.kaznic.eppclient.testing.TestProfile;
import kz.kaznic.eppclient.xml.DomainWire;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.w3c.dom.Element;

/** Raw XML submitted by an operator must be exactly one safe, non-login EPP command. */
class RawCommandXmlTest {
    private static final String EPP = "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\">";
    private static final String DOMAIN_CHECK =
            "<check><domain:check xmlns:domain=\"urn:ietf:params:xml:ns:domain-1.0\">"
                    + "<domain:name>example.kz</domain:name></domain:check></check>";

    private static String command(String inner) {
        return EPP + "<command>" + inner + "</command></epp>";
    }

    @Test
    void singleCommandReturnsItsOperation() {
        Element operation =
                RawCommandXml.validate(
                        "<?xml version=\"1.0\"?>\n"
                                + command(
                                        "\n  "
                                                + DOMAIN_CHECK
                                                + "<extension/><clTRID>RAW-1</clTRID>\n"));

        assertEquals("check", operation.getLocalName());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  \n "})
    void blankXmlIsRejected(String xml) {
        assertEquals(
                "EPP XML is required",
                assertThrows(IllegalArgumentException.class, () -> RawCommandXml.validate(xml))
                        .getMessage());
    }

    @Test
    void loginCannotBeSentRaw() {
        String login =
                command(
                        "<login><clID>r</clID><pw>p</pw><options><version>1.0</version>"
                                + "<lang>en</lang></options><svcs/></login>");

        assertEquals(
                "Login is managed by the application connection flow",
                assertThrows(IllegalArgumentException.class, () -> RawCommandXml.validate(login))
                        .getMessage());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "<epp xmlns=\"urn:example\"><command/></epp>",
                "<command xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"/>",
                "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"></epp>",
                "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><hello/></epp>",
                "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><command/><command/></epp>",
                "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\">text<command/></epp>",
                "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><command/></epp>",
                "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><command>x<check/></command></epp>",
                "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><command><check/><info/></command>"
                        + "</epp>",
                "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><command><clTRID>1</clTRID>"
                        + "</command></epp>"
            })
    void structuralViolationsAreRejected(String xml) {
        assertThrows(IllegalArgumentException.class, () -> RawCommandXml.validate(xml));
    }

    @Test
    void unsafeXmlIsRejected() {
        String xml = "<!DOCTYPE epp [<!ENTITY x SYSTEM \"file:///etc/passwd\">]>" + command("&x;");

        assertThrows(IllegalArgumentException.class, () -> RawCommandXml.validate(xml));
    }

    @Test
    void xmlLargerThanAFrameIsRejectedBeforeParsing() {
        String huge = "<!--" + "x".repeat(EppClient.MAX_REQUEST_XML_BYTES) + "-->";

        assertEquals(
                "EPP XML exceeds the frame limit",
                assertThrows(IllegalArgumentException.class, () -> RawCommandXml.validate(huge))
                        .getMessage());
    }

    @Test
    void responseTypeMustMatchTheOperationAndObject() {
        Element check = RawCommandXml.validate(command(DOMAIN_CHECK));
        var commands = TestProfile.DEFAULT.commands();

        RawCommandXml.requireResponseType(check, commands.domainCheck().name("a.kz").build());
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        RawCommandXml.requireResponseType(
                                check, commands.domainInfo().name("a.kz").build()));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        RawCommandXml.requireResponseType(
                                check, commands.hostCheck().name("ns1.a.kz").build()));
    }

    @Test
    void responseTypeRejectsSeveralObjects() {
        String twoObjects =
                command(
                        "<check><domain:check xmlns:domain=\""
                                + DomainWire.DOMAIN
                                + "\"/><domain:check xmlns:domain=\""
                                + DomainWire.DOMAIN
                                + "\"/></check>");
        Element check = RawCommandXml.validate(twoObjects);

        assertEquals(
                "Multiple EPP objects",
                assertThrows(
                                IllegalArgumentException.class,
                                () ->
                                        RawCommandXml.requireResponseType(
                                                check,
                                                TestProfile.DEFAULT
                                                        .commands()
                                                        .domainCheck()
                                                        .name("a.kz")
                                                        .build()))
                        .getMessage());
    }

    @Test
    void pollResponseTypeNeedsNoObject() {
        Element poll = RawCommandXml.validate(command("<poll op=\"req\"/>"));

        RawCommandXml.requireResponseType(poll, TestProfile.DEFAULT.commands().poll().build());
    }
}
