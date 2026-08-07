package kz.nic.epp.template;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class XmlTemplateRendererTest {
    @Test
    void substitutesAndEscapesTextAndAttributes() throws Exception {
        String xml = new XmlTemplateRenderer().render(
                "<epp xmlns='urn:ietf:params:xml:ns:epp-1.0'><command id='${id}'>${message}</command></epp>",
                Map.of("id", "a&b", "message", "<safe> & text"));
        assertTrue(xml.contains("id=\"a&amp;b\""));
        assertTrue(xml.contains("&lt;safe&gt; &amp; text"));
    }

    @Test
    void failsForMissingVariable() {
        assertThrows(TemplateException.class, () -> new XmlTemplateRenderer().render(
                "<epp>${missing}</epp>", Map.of()));
    }
}
