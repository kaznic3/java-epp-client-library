package kz.kaznic.eppclient.profile.v1;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import kz.kaznic.eppclient.command.ContactRules;
import kz.kaznic.eppclient.profile.EppGreeting;
import kz.kaznic.eppclient.profile.ProfileMatch;
import kz.kaznic.eppclient.xml.ContactWire;
import kz.kaznic.eppclient.xml.EppCodec;
import kz.kaznic.eppclient.xml.EppObjectUris;
import kz.kaznic.eppclient.xml.SessionXml;
import kz.kaznic.eppclient.xml.StandardExtensions;

/**
 * Profile {@code v1} of the .KZ registry, documentation release 01.06.2026. Each extension is
 * accepted under every URI form that the documents use in greeting examples; the first form the
 * server advertises is used on the wire.
 *
 * <p>The profile is a stateless value: create it with {@code new Profile()} wherever one is needed
 * (one instance may also serve any number of sessions). All instances are equal, so compare them
 * with {@link #equals(Object)}, never with {@code ==}; the instance {@link java.util.ServiceLoader}
 * creates for {@link kz.kaznic.eppclient.profile.ProfileRegistry#discover()} equals any other.
 */
public final class Profile implements kz.kaznic.eppclient.profile.Profile {
    /** URI forms of contact-ext-1.0 found in the registry documents, canonical first. */
    public static final List<String> CONTACT_EXTENSION_ALIASES =
            List.of(
                    ContactExtensionWire.NAMESPACE,
                    "http://www.nic.kz/contact-ext-1.0",
                    "http://nic.kz/contact-ext-1.0",
                    "urn:ietf:params:xml:ns:contact-ext-1.0");

    /** kz-law-ext 2.0 first; the 1.0 URIs (registration-purpose only) are the fallback. */
    public static final List<String> KZ_LAW_EXTENSION_2_ALIASES =
            List.of(
                    LawExtensionWire.NAMESPACE,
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
    private final CommandFactory commands = new CommandFactory(this, new ContactRules(true, false));

    private final EppCodec codec = new Codec(this);

    /**
     * Creates the profile, for example {@code EppClientConfig.builder().profile(new Profile())};
     * {@link java.util.ServiceLoader} also calls it reflectively.
     */
    public Profile() {}

    /**
     * Names this profile in the configuration and the user interface; it implements the
     * documentation release 01.06.2026.
     *
     * @return {@code v1}
     */
    @Override
    public String version() {
        return "v1";
    }

    /**
     * Orders this profile among installed profiles.
     *
     * @return 2026, the documentation release year
     */
    @Override
    public int priority() {
        return 2026;
    }

    /**
     * Supplies the RFC builders plus account:info, validated by the registry rules.
     *
     * @return shared command factory
     */
    @Override
    public CommandFactory commands() {
        return commands;
    }

    /**
     * Supplies the codec for the registry extensions.
     *
     * @return shared {@link Codec}
     */
    @Override
    public EppCodec codec() {
        return codec;
    }

    /**
     * Requests every standard object namespace the server advertises: contact, domain and host.
     *
     * @param greeting capabilities advertised before login
     * @return advertised object namespaces
     */
    @Override
    public List<String> loginObjectUris(EppGreeting greeting) {
        return EppObjectUris.supported(greeting);
    }

    /**
     * Accepts a server that advertises EPP 1.0, the contact namespace and one URI form of
     * contact-ext-1.0.
     *
     * @param greeting capabilities advertised before login
     * @return compatible match, or the list of missing capabilities
     */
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

    /**
     * Every advertised extension this profile implements, one URI per extension.
     *
     * @param greeting capabilities advertised before login
     * @return Registry extension URIs followed by the advertised secDNS and RGP URIs
     */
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

    /**
     * The registry rejects the RFC hello frame with 2000; see {@link SessionXml#commandHello()}.
     *
     * @return hello wrapped in a command element
     */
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

    /**
     * Describes this profile by its version.
     *
     * @return {@code v1}
     */
    @Override
    public String toString() {
        return version();
    }

    /**
     * Profiles of this class are stateless, so any two instances are interchangeable.
     *
     * @param other object to compare
     * @return true for another {@code Profile}
     */
    @Override
    public boolean equals(Object other) {
        return other instanceof Profile;
    }

    /**
     * Consistent with {@link #equals(Object)}.
     *
     * @return hash of the version
     */
    @Override
    public int hashCode() {
        return version().hashCode();
    }

    static String matchingExtension(EppGreeting greeting, List<String> aliases) {
        return aliases.stream().filter(greeting.extensionUris()::contains).findFirst().orElse(null);
    }
}
