package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import java.util.Base64;

/** DNSKEY material represented by RFC 5910 secDNS:keyData. */
public record DnsSecKeyData(int flags, int protocol, int algorithm, String publicKey) {
    public DnsSecKeyData {
        unsignedShort(flags, "DNSSEC flags");
        if (protocol != 3) throw new IllegalArgumentException("DNSSEC protocol must be 3");
        unsignedByte(algorithm, "DNSSEC algorithm");
        publicKey = required(publicKey, "DNSSEC public key").replaceAll("\\s+", "");
        try {
            if (Base64.getDecoder().decode(publicKey).length == 0)
                throw new IllegalArgumentException("DNSSEC public key must not be empty");
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("DNSSEC public key must be valid Base64", exception);
        }
    }

    static void unsignedByte(int value, String name) {
        if (value < 0 || value > 255)
            throw new IllegalArgumentException(name + " must be between 0 and 255");
    }

    static void unsignedShort(int value, String name) {
        if (value < 0 || value > 65_535)
            throw new IllegalArgumentException(name + " must be between 0 and 65535");
    }
}
