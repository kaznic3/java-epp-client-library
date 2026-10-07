package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.required;

public record HostAddress(String address, String ipVersion) {
    public HostAddress {
        address = required(address, "host address");
        ipVersion = required(ipVersion, "IP version");
        if (!ipVersion.equals("v4") && !ipVersion.equals("v6"))
            throw new IllegalArgumentException("IP version must be v4 or v6");
    }
}
