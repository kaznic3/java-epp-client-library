package kz.newt.eppclient.web.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class NcaLayerTest {
    @Test
    void scriptAsksBasicsForADetachedCmsWithoutTimestamp() throws IOException {
        String script;
        try (InputStream in = NcaLayer.class.getResourceAsStream("ncalayer-sign.js")) {
            assertNotNull(in);
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertTrue(script.contains("'kz.gov.pki.knca.basics'"));
        assertTrue(script.contains("encapsulate: false"));
        assertTrue(script.contains("decode: true"));
        assertTrue(script.contains("wss://127.0.0.1:13579/"));
        // NCALayer answers with a PEM block; the script strips the armor before returning.
        assertTrue(script.contains("BEGIN|END"));
        // NCALayer would stamp under a policy the registry rejects; the client stamps itself.
        assertFalse(script.contains("tsaProfile:"));
    }

    @Test
    void rejectionReasonsBecomeOperatorMessages() {
        assertTrue(NcaLayer.explain("Error: unavailable").startsWith("NCALayer не отвечает"));
        assertEquals("Подписание отменено в NCALayer.", NcaLayer.explain("cancelled"));
        assertTrue(NcaLayer.explain("closed").contains("закрыл соединение"));
        assertEquals(
                "NCALayer вернул ошибку: 500: Key not found",
                NcaLayer.explain("Error: error:500: Key not found"));
    }
}
