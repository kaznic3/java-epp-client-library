package kz.newt.eppclient;

import kz.newt.eppclient.command.RawEppCommand;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RawEppCommandTest {
    private static final String PREFIX = "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\">";

    @Test void permitsCommandWithUnknownExtension() {
        RawEppCommand command = new RawEppCommand(EppSpecification.KAZNIC_2026_06_01,
                PREFIX + "<command><check><x:check xmlns:x=\"urn:vendor:test\"/></check><clTRID>x</clTRID></command></epp>");
        assertEquals("raw:command", command.operation());
    }

    @Test void blocksSessionCommandsAndXxe() {
        assertThrows(IllegalArgumentException.class, () -> new RawEppCommand(EppSpecification.KAZNIC_2026_06_01,
                PREFIX + "<login/></epp>"));
        assertThrows(IllegalArgumentException.class, () -> new RawEppCommand(EppSpecification.KAZNIC_2026_06_01,
                "<!DOCTYPE epp [<!ENTITY xxe SYSTEM 'file:///etc/passwd'>]>" + PREFIX + "<command><poll op=\"req\"/></command></epp>"));
    }

    @Test void redactsObjectAndDnsSecrets() {
        String xml = "<x><pw>secret</pw><publicKey>key</publicKey><digest>AABB</digest><signatureValue>cms</signatureValue></x>";
        String redacted = EppXml.redactSecrets(xml);
        assertFalse(redacted.contains("secret"));
        assertFalse(redacted.contains("AABB"));
        assertFalse(redacted.contains("cms"));
    }
}
