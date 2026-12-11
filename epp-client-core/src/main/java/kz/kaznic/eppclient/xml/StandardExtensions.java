package kz.kaznic.eppclient.xml;

import java.util.List;
import kz.kaznic.eppclient.profile.EppGreeting;

/** IETF extension URIs implemented by the core codec. */
public final class StandardExtensions {
    /** RFC 5910 DNSSEC mapping; the older RFC 4310 secDNS-1.0 is not supported. */
    public static final String SEC_DNS = SecDnsWire.NAMESPACE;

    private StandardExtensions() {}

    /**
     * Standard extension URIs the server advertises, for the login svcExtension list.
     *
     * @param greeting capabilities advertised before login
     * @return the advertised secDNS namespace, or an empty list
     */
    public static List<String> advertised(EppGreeting greeting) {
        return List.of(SEC_DNS).stream().filter(greeting.extensionUris()::contains).toList();
    }
}
