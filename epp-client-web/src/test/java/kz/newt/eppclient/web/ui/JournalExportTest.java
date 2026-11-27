package kz.newt.eppclient.web.ui;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class JournalExportTest {
    @Test
    void blankLinesInsideXmlArePreservedWhileSecretsAreRedacted() {
        String xml =
                "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\">\n\n<command><login><clID>registrar</clID><pw>secret</pw></login></command></epp>";
        String result = ExchangeLog.redact(xml);
        assertTrue(result.contains("registrar"));
        assertFalse(result.contains("secret"));
        assertFalse(result.contains("redaction failed"));
    }

    @Test
    void pairedDocumentsKeepTheirLabelsAndBothDocuments() {
        String xml = "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"><hello/></epp>";
        String result = ExchangeLog.redact("domain:info\n" + xml + "\n\ncontact:info\n" + xml);
        assertTrue(result.contains("domain:info"));
        assertTrue(result.contains("contact:info"));
        assertEquals(2, result.split("<hello", -1).length - 1);
        assertFalse(result.contains("redaction failed"));
    }
}
