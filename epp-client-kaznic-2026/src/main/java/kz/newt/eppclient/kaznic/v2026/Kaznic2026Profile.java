package kz.newt.eppclient.kaznic.v2026;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import kz.newt.eppclient.command.ContactRules;
import kz.newt.eppclient.profile.EppGreeting;
import kz.newt.eppclient.profile.EppProfile;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.profile.ProfileMatch;
import kz.newt.eppclient.xml.ContactWire;
import kz.newt.eppclient.xml.EppCodec;
import kz.newt.eppclient.xml.EppObjectUris;
import kz.newt.eppclient.xml.SessionXml;
import kz.newt.eppclient.xml.StandardExtensions;

/**
 * The single profile of the KazNIC documentation release 01.06.2026. Each extension is accepted
 * under every URI form that the documents use in greeting examples; the first form the server
 * advertises is used on the wire.
 */
public final class Kaznic2026Profile implements EppProfile {
    /** Exact identifier kaznic:2026; the configuration may also use the label v1. */
    public static final ProfileId ID = new ProfileId("kaznic", "2026");

    /** Shared stateless instance returned by the service provider. */
    public static final Kaznic2026Profile INSTANCE = new Kaznic2026Profile();

    /** URI forms of contact-ext-1.0 found in the KazNIC documents, canonical first. */
    public static final List<String> CONTACT_EXTENSION_ALIASES =
            List.of(
                    ContactExtensionWire.NAMESPACE,
                    "http://www.nic.kz/contact-ext-1.0",
                    "http://nic.kz/contact-ext-1.0",
                    "urn:ietf:params:xml:ns:contact-ext-1.0");

    /** kz-law-ext 2.0 first; the 1.0 URIs (registration-purpose only) are the fallback. */
    public static final List<String> KZ_LAW_EXTENSION_2_ALIASES =
            List.of(
                    KzLawExtensionWire.NAMESPACE,
                    "http://www.nic.kz/kz-law-ext-2.0",
                    "http://nic.kz/kz-law-ext-2.0");

    /** URI forms of kz-law-ext 1.0, which carries only the registration purpose. */
    public static final List<String> KZ_LAW_EXTENSION_1_ALIASES =
            List.of(
                    "urn:kaznic:params:xml:ns:kz-law-ext-1.0",
                    "http://www.nic.kz/kz-law-ext-1.0",
                    "http://nic.kz/kz-law-ext-1.0");

    /** All kz-law-ext URI forms in preference order: 2.0 before 1.0. */
    public static final List<String> KZ_LAW_EXTENSION_ALIASES =
            Stream.concat(KZ_LAW_EXTENSION_2_ALIASES.stream(), KZ_LAW_EXTENSION_1_ALIASES.stream())
                    .toList();

    /** URI forms of srvloc-1.0, canonical first. */
    public static final List<String> SERVER_LOCATION_ALIASES =
            List.of(
                    ServerLocationWire.NAMESPACE,
                    "http://nic.kz/srvloc-1.0",
                    "http://www.nic.kz/srvloc-1.0");

    /** URI forms of account-1.0, including the request namespace of the registry example. */
    public static final List<String> ACCOUNT_ALIASES =
            List.of(
                    AccountWire.NAMESPACE,
                    "http://nic.kz/account-1.0",
                    "http://www.nic.kz/account-1.0",
                    AccountWire.REQUEST_NAMESPACE);

    /**
     * Appendix 1: residenceDetails is required for a contact that is (or becomes) a registrant;
     * other contacts may omit it. Whether a contact is a registrant is known only to the server.
     */
    private final KaznicCommandFactory commands =
            new KaznicCommandFactory(ID, new ContactRules(true, false));

    private final EppCodec codec = new Kaznic2026Codec(ID);

    private Kaznic2026Profile() {}

    @Override
    public ProfileId id() {
        return ID;
    }

    @Override
    public String versionLabel() {
        return "v1";
    }

    @Override
    public int priority() {
        return 2026;
    }

    @Override
    public KaznicCommandFactory commands() {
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

    /** Every advertised extension this profile implements, one URI per extension. */
    @Override
    public List<String> loginExtensionUris(EppGreeting greeting) {
        List<String> uris =
                new ArrayList<>(
                        Stream.of(
                                        CONTACT_EXTENSION_ALIASES,
                                        KZ_LAW_EXTENSION_ALIASES,
                                        SERVER_LOCATION_ALIASES,
                                        ACCOUNT_ALIASES)
                                .map(aliases -> matchingExtension(greeting, aliases))
                                .filter(Objects::nonNull)
                                .toList());
        uris.addAll(StandardExtensions.advertised(greeting));
        return uris;
    }

    /** KazNIC rejects the RFC hello frame with 2000; see {@link SessionXml#commandHello()}. */
    @Override
    public String helloRequest() {
        return SessionXml.commandHello();
    }

    /**
     * True when the server advertises one of the URI forms of an extension.
     *
     * @param greeting capabilities advertised before login
     * @param aliases URI forms of one extension
     * @return true when at least one form is advertised
     */
    public static boolean advertises(EppGreeting greeting, List<String> aliases) {
        return matchingExtension(greeting, aliases) != null;
    }

    static String matchingExtension(EppGreeting greeting, List<String> aliases) {
        return aliases.stream().filter(greeting.extensionUris()::contains).findFirst().orElse(null);
    }
}
