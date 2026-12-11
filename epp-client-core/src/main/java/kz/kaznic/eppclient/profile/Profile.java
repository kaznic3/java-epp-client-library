package kz.kaznic.eppclient.profile;

import java.util.List;
import kz.kaznic.eppclient.command.EppCommandFactory;
import kz.kaznic.eppclient.xml.ContactWire;
import kz.kaznic.eppclient.xml.DomainWire;
import kz.kaznic.eppclient.xml.EppCodec;
import kz.kaznic.eppclient.xml.SessionXml;

/** Strategy combining compatibility rules, command factory and wire codec. */
public interface Profile {
    /**
     * Names the version of this profile, a stable user-facing generation independent of the EPP
     * protocol version; installed profiles have versions that differ ignoring case.
     *
     * @return non-blank version such as v1
     */
    String version();

    /**
     * Tells whether a configured profile setting ({@code server.profile}) names this profile: the
     * setting, with surrounding whitespace ignored, equals the {@link #version() version} ignoring
     * case, such as v1 or V1. Any other text matches nothing.
     *
     * @param setting version text; null matches nothing
     * @return true when the setting names this profile
     */
    default boolean matches(String setting) {
        if (setting == null) return false;
        return setting.trim().equalsIgnoreCase(version());
    }

    /**
     * Baseline EPP protocol version used by the existing profile SPI.
     *
     * @return protocol version sent in login options
     */
    default String eppVersion() {
        return "1.0";
    }

    /**
     * Orders installed profiles; higher values are preferred by tools that list them.
     *
     * @return relative priority
     */
    int priority();

    /**
     * Decides whether this profile can talk to the server that sent the greeting.
     *
     * @param greeting capabilities advertised before login
     * @return compatibility decision with operator-readable reasons
     */
    ProfileMatch match(EppGreeting greeting);

    /**
     * Supplies builders for the commands this profile supports.
     *
     * @return command factory bound to this profile
     */
    EppCommandFactory commands();

    /**
     * Supplies the XML encoder and decoder for this profile.
     *
     * @return wire codec bound to this profile
     */
    EppCodec codec();

    /**
     * Contact is always requested; domain only when the server advertises it.
     *
     * @param greeting capabilities advertised before login
     * @return object namespaces listed in the login svcs element
     */
    default List<String> loginObjectUris(EppGreeting greeting) {
        return greeting.objectUris().contains(DomainWire.DOMAIN)
                ? List.of(ContactWire.CONTACT, DomainWire.DOMAIN)
                : List.of(ContactWire.CONTACT);
    }

    /**
     * Selects extension namespaces requested at login.
     *
     * @param greeting capabilities advertised before login
     * @return extension namespaces listed in svcExtension; none by default
     */
    default List<String> loginExtensionUris(EppGreeting greeting) {
        return List.of();
    }

    /**
     * Keep-alive frame; RFC 5730 section 2.3 unless the registry expects another form.
     *
     * @return complete hello XML document
     */
    default String helloRequest() {
        return SessionXml.hello();
    }
}
