package kz.kaznic.eppclient.xml;

import java.util.List;
import kz.kaznic.eppclient.profile.EppGreeting;

/** IETF extension URIs implemented by the core codec. */
public final class StandardExtensions {
    /** RFC 5910 DNSSEC mapping; the older RFC 4310 secDNS-1.0 is not supported. */
    public static final String SEC_DNS = SecDnsWire.NAMESPACE;

    /** RFC 3915 Registry Grace Period mapping. */
    public static final String RGP = RgpWire.NAMESPACE;

    private StandardExtensions() {}

    /**
     * Standard extension URIs the server advertises, for the login svcExtension list.
     *
     * @param greeting capabilities advertised before login
     * @return advertised secDNS and RGP namespaces in that order
     */
    public static List<String> advertised(EppGreeting greeting) {
        return List.of(SEC_DNS, RGP).stream().filter(greeting.extensionUris()::contains).toList();
    }
}
