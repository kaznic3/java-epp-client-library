package kz.newt.eppclient.web.session;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

/** Round trip through the Windows Data Protection API of the current user. */
@EnabledOnOs(OS.WINDOWS)
class DpapiTest {
    @BeforeEach
    void requireDpapi() {
        assumeTrue(Dpapi.available(), "crypt32.dll is not reachable (native access denied?)");
    }

    @Test
    void protectedValueIsEncryptedAndReadsBack() {
        byte[] plain = "Пароль-EPP: p@ss/1".getBytes(StandardCharsets.UTF_8);

        byte[] encrypted = Dpapi.protect(plain);

        assertFalse(Arrays.equals(plain, encrypted));
        assertArrayEquals(plain, Dpapi.unprotect(encrypted));
    }

    @Test
    void damagedValueIsRejected() {
        byte[] encrypted = Dpapi.protect("secret".getBytes(StandardCharsets.UTF_8));
        encrypted[encrypted.length - 1] ^= 0x5A;

        assertThrows(IllegalStateException.class, () -> Dpapi.unprotect(encrypted));
    }
}
