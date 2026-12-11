package kz.kaznic.eppclient.command;

import static kz.kaznic.eppclient.command.CommandValidation.required;

import java.net.Inet6Address;
import java.util.regex.Pattern;

/**
 * RFC 5732 host:addr. The literal must match its declared version: dotted-quad IPv4 (RFC 791) or an
 * RFC 4291 IPv6 text form without a zone index.
 *
 * @param address IP address assigned to the host object.
 * @param ipVersion Address family, either IPv4 or IPv6.
 */
public record HostAddress(String address, String ipVersion) {
    private static final String OCTET = "(25[0-5]|2[0-4][0-9]|1[0-9]{2}|[1-9]?[0-9])";
    private static final Pattern IPV4 = Pattern.compile(OCTET + "(\\." + OCTET + "){3}");

    /**
     * Trims both values and checks the literal against its family.
     *
     * @throws IllegalArgumentException if a value is blank, the family is not v4 or v6, or the
     *     address is not a valid literal of that family
     */
    public HostAddress {
        address = required(address, "host address");
        ipVersion = required(ipVersion, "IP version");
        switch (ipVersion) {
            case "v4" -> {
                if (!IPV4.matcher(address).matches())
                    throw new IllegalArgumentException("Invalid IPv4 address: " + address);
            }
            case "v6" -> {
                try {
                    if (address.contains("%") || !address.contains(":"))
                        throw new IllegalArgumentException(address);
                    Inet6Address.ofLiteral(address);
                } catch (IllegalArgumentException exception) {
                    throw new IllegalArgumentException(
                            "Invalid IPv6 address: " + address, exception);
                }
            }
            default -> throw new IllegalArgumentException("IP version must be v4 or v6");
        }
    }
}
