package kz.kaznic.eppclient.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Only client-settable statuses (RFC 5731-5733) are accepted from applications. */
class StatusCodesTest {
    @Test
    void everyClientStatusIsAcceptedForItsObject() {
        for (String status : StatusCodes.DOMAIN_CLIENT)
            assertEquals(status, StatusCodes.domain(status));
        for (String status : StatusCodes.CONTACT_CLIENT)
            assertEquals(status, StatusCodes.contact(status));
        for (String status : StatusCodes.HOST_CLIENT)
            assertEquals(status, StatusCodes.host(status));
    }

    @Test
    void statusIsTrimmed() {
        assertEquals("clientHold", StatusCodes.domain(" clientHold "));
    }

    @Test
    void objectSpecificStatusesAreNotInterchangeable() {
        assertThrows(IllegalArgumentException.class, () -> StatusCodes.contact("clientHold"));
        assertThrows(IllegalArgumentException.class, () -> StatusCodes.host("clientHold"));
        assertThrows(
                IllegalArgumentException.class, () -> StatusCodes.host("clientTransferProhibited"));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"ok", "serverHold", "pendingDelete", "inactive", "linked", "clienthold", ""})
    void serverAndUnknownStatusesAreRejected(String status) {
        assertThrows(IllegalArgumentException.class, () -> StatusCodes.domain(status));
    }

    @Test
    void rejectionListsTheAllowedStatusesSorted() {
        IllegalArgumentException failure =
                assertThrows(IllegalArgumentException.class, () -> StatusCodes.host("serverHold"));

        assertEquals(
                "Status serverHold cannot be set by a client on a host; allowed:"
                        + " [clientDeleteProhibited, clientUpdateProhibited]",
                failure.getMessage());
        assertTrue(StatusCodes.DOMAIN_CLIENT.containsAll(StatusCodes.CONTACT_CLIENT));
    }
}
