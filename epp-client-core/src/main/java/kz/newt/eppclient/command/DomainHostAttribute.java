package kz.newt.eppclient.command;

import java.util.List;

/**
 * RFC 5731 domain:hostAttr: a name server name with optional glue addresses.
 *
 * @param hostName Host name included as an external host attribute.
 * @param addresses IP addresses supplied for the host attribute.
 */
public record DomainHostAttribute(String hostName, List<HostAddress> addresses) {
    public DomainHostAttribute {
        hostName = DomainNames.normalize(hostName, "nameserver");
        addresses = CommandValidation.copy(addresses);
    }
}
