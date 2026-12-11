package kz.kaznic.eppclient.command;

import java.util.Set;

/**
 * Status values a client may add or remove. RFC 5731 2.3, RFC 5732 2.3 and RFC 5733 2.2 reserve
 * every {@code server*}, {@code pending*}, {@code ok}, {@code linked} and {@code inactive} value
 * for the server; registry-specific statuses such as {@code registrantIdentityVerified} are also
 * set only by the registry.
 */
public final class StatusCodes {
    /** Domain statuses a client may add or remove. */
    public static final Set<String> DOMAIN_CLIENT =
            Set.of(
                    "clientDeleteProhibited",
                    "clientHold",
                    "clientRenewProhibited",
                    "clientTransferProhibited",
                    "clientUpdateProhibited");

    /** Contact statuses a client may add or remove. */
    public static final Set<String> CONTACT_CLIENT =
            Set.of("clientDeleteProhibited", "clientTransferProhibited", "clientUpdateProhibited");

    /** Host statuses a client may add or remove. */
    public static final Set<String> HOST_CLIENT =
            Set.of("clientDeleteProhibited", "clientUpdateProhibited");

    private StatusCodes() {}

    static String domain(String value) {
        return check(value, DOMAIN_CLIENT, "domain");
    }

    static String contact(String value) {
        return check(value, CONTACT_CLIENT, "contact");
    }

    static String host(String value) {
        return check(value, HOST_CLIENT, "host");
    }

    private static String check(String value, Set<String> allowed, String object) {
        String status = CommandValidation.required(value, "status");
        if (!allowed.contains(status)) {
            throw new IllegalArgumentException(
                    "Status "
                            + status
                            + " cannot be set by a client on a "
                            + object
                            + "; allowed: "
                            + allowed.stream().sorted().toList());
        }
        return status;
    }
}
