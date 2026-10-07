package kz.newt.eppclient.profile;

import java.util.List;
import kz.newt.eppclient.command.EppCommandFactory;
import kz.newt.eppclient.xml.ContactWire;
import kz.newt.eppclient.xml.DomainWire;
import kz.newt.eppclient.xml.EppCodec;
import kz.newt.eppclient.xml.SessionXml;

/** Strategy combining compatibility rules, command factory and wire codec. */
public interface EppProfile {
    ProfileId id();

    /** Stable user-facing generation label; independent of the EPP protocol version. */
    default String versionLabel() {
        return id().version();
    }

    /** Baseline EPP protocol version used by the existing profile SPI. */
    default String eppVersion() {
        return "1.0";
    }

    int priority();

    ProfileMatch match(EppGreeting greeting);

    EppCommandFactory commands();

    EppCodec codec();

    /** Contact is always requested; domain only when the server advertises it. */
    default List<String> loginObjectUris(EppGreeting greeting) {
        return greeting.objectUris().contains(DomainWire.DOMAIN)
                ? List.of(ContactWire.CONTACT, DomainWire.DOMAIN)
                : List.of(ContactWire.CONTACT);
    }

    default List<String> loginExtensionUris(EppGreeting greeting) {
        return List.of();
    }

    /** Keep-alive frame; RFC 5730 section 2.3 unless the registry expects another form. */
    default String helloRequest() {
        return SessionXml.hello();
    }
}
