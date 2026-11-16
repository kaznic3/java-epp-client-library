package kz.newt.eppclient.profile;

import java.util.List;
import kz.newt.eppclient.command.EppCommandFactory;
import kz.newt.eppclient.xml.ContactWire;
import kz.newt.eppclient.xml.DomainWire;
import kz.newt.eppclient.xml.EppCodec;
import kz.newt.eppclient.xml.SessionXml;

/** Strategy combining compatibility rules, command factory and wire codec. */
public interface EppProfile {
    /**
     * Identifies this profile implementation.
     *
     * @return stable family:version identifier
     */
    ProfileId id();

    /**
     * Stable user-facing generation label; independent of the EPP protocol version.
     *
     * @return label such as v1; defaults to the identifier version
     */
    default String versionLabel() {
        return id().version();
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
     * Orders profiles of the same family; higher values are preferred by tools that list them.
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
