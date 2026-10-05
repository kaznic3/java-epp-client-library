package kz.newt.eppclient.profile;

import java.util.List;
import kz.newt.eppclient.command.EppCommandFactory;
import kz.newt.eppclient.xml.EppCodec;

/** Strategy combining compatibility rules, command factory and wire codec. */
public interface EppProfile {
    ProfileId id();

    int priority();

    ProfileMatch match(EppGreeting greeting);

    EppCommandFactory commands();

    EppCodec codec();

    default List<String> loginObjectUris(EppGreeting greeting) {
        return List.of("urn:ietf:params:xml:ns:contact-1.0");
    }

    default List<String> loginExtensionUris(EppGreeting greeting) {
        return List.of();
    }
}
