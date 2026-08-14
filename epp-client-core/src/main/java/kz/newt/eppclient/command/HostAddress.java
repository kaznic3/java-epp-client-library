package kz.newt.eppclient.command;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Objects;

import static kz.newt.eppclient.command.EppValidation.required;

/** IPv4- или IPv6-адрес хост-объекта. */
public record HostAddress(IpVersion version, String value) {
    public HostAddress {
        version = Objects.requireNonNull(version, "IP version");
        value = required(value, "host IP address");
        if (version == IpVersion.V4) validateIpv4(value);
        else validateIpv6(value);
    }

    private static void validateIpv4(String value) {
        String[] parts = value.split("\\.", -1);
        if (parts.length != 4) throw invalid("IPv4", value);
        for (String part : parts) {
            if (!part.matches("[0-9]{1,3}") || Integer.parseInt(part) > 255) {
                throw invalid("IPv4", value);
            }
        }
    }

    private static void validateIpv6(String value) {
        if (!value.contains(":")) throw invalid("IPv6", value);
        try {
            InetAddress address = InetAddress.getByName(value);
            if (!(address instanceof Inet6Address)) throw invalid("IPv6", value);
        } catch (UnknownHostException exception) {
            throw invalid("IPv6", value);
        }
    }

    private static IllegalArgumentException invalid(String version, String value) {
        return new IllegalArgumentException(version + " address has invalid format: " + value);
    }
}
