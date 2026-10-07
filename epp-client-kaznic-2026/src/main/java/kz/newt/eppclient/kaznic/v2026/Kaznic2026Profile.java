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
import kz.newt.eppclient.xml.EppObjectUris;
import kz.newt.eppclient.xml.SessionXml;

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

    /** Both URIs appear in the kz-law-ext 2.0.1 greeting example; the URN is preferred. */
    public static final List<String> KZ_LAW_EXTENSION_ALIASES =
            List.of(KzLawExtensionWire.NAMESPACE, "http://www.nic.kz/kz-law-ext-2.0");

    private final EppCommandFactory commands =
            new DefaultEppCommandFactory(ID, ContactRules.withRequiredResidence());
    private final EppCodec codec = new Kaznic2026Codec(ID);

    private Kaznic2026Profile() {}

    @Override
    public ProfileId id() {
        return ID;
    }

    @Override
    public String versionLabel() {
        return "v2";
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
    public List<String> loginObjectUris(EppGreeting greeting) {
        return EppObjectUris.supported(greeting);
    }

    @Override
    public ProfileMatch match(EppGreeting greeting) {
        List<String> reasons = new ArrayList<>();
        if (!greeting.versions().contains("1.0")) reasons.add("server does not advertise EPP 1.0");
        if (!greeting.objectUris().contains(ContactWire.CONTACT)) {
            reasons.add("server does not advertise " + ContactWire.CONTACT);
        }
        if (matchingExtension(greeting, CONTACT_EXTENSION_ALIASES) == null) {
            reasons.add("server does not advertise a supported contact-ext-1.0 URI");
        }
        return reasons.isEmpty() ? ProfileMatch.success() : new ProfileMatch(false, reasons);
    }

    /** contact-ext is mandatory for this profile; kz-law-ext is requested only when advertised. */
    @Override
    public List<String> loginExtensionUris(EppGreeting greeting) {
        return java.util.stream.Stream.of(CONTACT_EXTENSION_ALIASES, KZ_LAW_EXTENSION_ALIASES)
                .map(aliases -> matchingExtension(greeting, aliases))
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    /** KazNIC rejects the RFC hello frame with 2000; see {@link SessionXml#commandHello()}. */
    @Override
    public String helloRequest() {
        return SessionXml.commandHello();
    }

    private static String matchingExtension(EppGreeting greeting, List<String> aliases) {
        return aliases.stream().filter(greeting.extensionUris()::contains).findFirst().orElse(null);
    }
}
