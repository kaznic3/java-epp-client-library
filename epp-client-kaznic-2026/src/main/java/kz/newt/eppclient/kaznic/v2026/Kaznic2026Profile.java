package kz.newt.eppclient.kaznic.v2026;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.command.ContactRules;
import kz.newt.eppclient.command.DefaultEppCommandFactory;
import kz.newt.eppclient.command.EppCommandFactory;
import kz.newt.eppclient.profile.EppGreeting;
import kz.newt.eppclient.profile.EppProfile;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.profile.ProfileMatch;
import kz.newt.eppclient.xml.ContactWire;
import kz.newt.eppclient.xml.EppCodec;

/** Working test profile based on the KazNIC 2026 contact extension. */
public final class Kaznic2026Profile implements EppProfile {
    public static final ProfileId ID = new ProfileId("kaznic", "2026");
    public static final Kaznic2026Profile INSTANCE = new Kaznic2026Profile();
    public static final List<String> CONTACT_EXTENSION_ALIASES =
            List.of(
                    ContactExtensionWire.NAMESPACE,
                    "http://www.nic.kz/contact-ext-1.0",
                    "http://nic.kz/contact-ext-1.0",
                    "urn:ietf:params:xml:ns:contact-ext-1.0");

    private final EppCommandFactory commands =
            new DefaultEppCommandFactory(ID, ContactRules.withRequiredResidence());
    private final EppCodec codec = new Kaznic2026Codec(ID);

    private Kaznic2026Profile() {}

    @Override
    public ProfileId id() {
        return ID;
    }

    @Override
    public int priority() {
        return 2026;
    }

    @Override
    public EppCommandFactory commands() {
        return commands;
    }

    @Override
    public EppCodec codec() {
        return codec;
    }

    @Override
    public ProfileMatch match(EppGreeting greeting) {
        List<String> reasons = new ArrayList<>();
        if (!greeting.versions().contains("1.0")) reasons.add("server does not advertise EPP 1.0");
        if (!greeting.objectUris().contains(ContactWire.CONTACT)) {
            reasons.add("server does not advertise " + ContactWire.CONTACT);
        }
        if (matchingExtension(greeting) == null) {
            reasons.add("server does not advertise a supported contact-ext-1.0 URI");
        }
        return reasons.isEmpty() ? ProfileMatch.success() : new ProfileMatch(false, reasons);
    }

    @Override
    public List<String> loginExtensionUris(EppGreeting greeting) {
        String extension = matchingExtension(greeting);
        return extension == null ? List.of() : List.of(extension);
    }

    private static String matchingExtension(EppGreeting greeting) {
        return CONTACT_EXTENSION_ALIASES.stream()
                .filter(greeting.extensionUris()::contains)
                .findFirst()
                .orElse(null);
    }
}
