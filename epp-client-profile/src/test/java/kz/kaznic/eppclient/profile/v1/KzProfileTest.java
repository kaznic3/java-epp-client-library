package kz.kaznic.eppclient.profile.v1;

import static kz.kaznic.eppclient.profile.v1.KzFixtures.KZ_LAW_1;
import static kz.kaznic.eppclient.profile.v1.KzFixtures.fullGreeting;
import static kz.kaznic.eppclient.profile.v1.KzFixtures.greeting;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.ServiceLoader;
import java.util.Set;
import kz.kaznic.eppclient.EppConfigFile;
import kz.kaznic.eppclient.profile.EppGreeting;
import kz.kaznic.eppclient.profile.ProfileMatch;
import kz.kaznic.eppclient.profile.ProfileRegistry;
import kz.kaznic.eppclient.profile.ProfileSelectionException;
import kz.kaznic.eppclient.profile.ProfileSelector;
import kz.kaznic.eppclient.xml.ContactWire;
import kz.kaznic.eppclient.xml.DomainWire;
import kz.kaznic.eppclient.xml.HostWire;
import kz.kaznic.eppclient.xml.StandardExtensions;
import org.junit.jupiter.api.Test;

/** Profile identity, ServiceLoader discovery, greeting matching and login URIs. */
class KzProfileTest {
    private static final Profile PROFILE = new Profile();

    @Test
    void serviceLoaderDiscoversTheKzProfile() {
        ProfileRegistry registry = ProfileRegistry.discover();

        assertInstanceOf(Profile.class, registry.find("v1").orElseThrow());
        assertEquals(PROFILE, registry.find("v1").orElseThrow());
        assertEquals(PROFILE, registry.find("V1").orElseThrow());
        assertEquals(PROFILE, registry.find(" v1 ").orElseThrow());
        assertTrue(registry.find("2026").isEmpty());
        assertTrue(registry.find("v2").isEmpty());
        assertTrue(registry.find("kz:2026").isEmpty());
        assertTrue(registry.find("kz:v1").isEmpty());
    }

    @Test
    void settingsFilesResolveTheProfileThroughDiscovery() {
        for (String setting : List.of("v1", "V1", " v1 ")) {
            java.util.Properties settings = new java.util.Properties();
            settings.setProperty("server.host", "epp.example.kz");
            settings.setProperty("server.profile", setting);

            assertEquals(
                    PROFILE,
                    EppConfigFile.parseClient(settings, java.nio.file.Path.of(".")).profile(),
                    setting);
        }
        java.util.Properties unknown = new java.util.Properties();
        unknown.setProperty("server.host", "epp.example.kz");
        for (String setting : List.of("v2", "2026", "kz:2026")) {
            unknown.setProperty("server.profile", setting);
            IllegalArgumentException failure =
                    assertThrows(
                            IllegalArgumentException.class,
                            () -> EppConfigFile.parseClient(unknown, java.nio.file.Path.of(".")));
            assertEquals(
                    "Unknown EPP profile " + setting + "; installed profiles: [v1]",
                    failure.getMessage());
        }
    }

    @Test
    void serviceLoaderListsTheProfileAndInstancesAreInterchangeable() {
        List<kz.kaznic.eppclient.profile.Profile> loaded =
                ServiceLoader.load(kz.kaznic.eppclient.profile.Profile.class).stream()
                        .map(ServiceLoader.Provider::get)
                        .toList();

        assertEquals(1, loaded.size());
        assertEquals(PROFILE, loaded.get(0));
        assertEquals(PROFILE, new Profile());
        assertEquals(PROFILE.hashCode(), new Profile().hashCode());
    }

    @Test
    void identityAndPriority() {
        assertEquals("v1", PROFILE.version());
        assertEquals("v1", PROFILE.toString());
        assertTrue(PROFILE.matches("V1"));
        assertFalse(PROFILE.matches("2026"));
        assertEquals("1.0", PROFILE.eppVersion());
        assertEquals(2026, PROFILE.priority());
        assertSame(PROFILE, PROFILE.codec().profile());
        assertSame(PROFILE, PROFILE.commands().profile());
        assertSame(PROFILE, PROFILE.commands().accountInfo().build().profile());
    }

    @Test
    void commandsAddAccountInfoToTheRfcOperations() {
        Set<String> operations = PROFILE.commands().supportedOperations();

        assertTrue(operations.contains("account:info"));
        assertTrue(operations.contains("domain:create"));
        assertTrue(operations.contains("session:poll"));
        assertThrows(UnsupportedOperationException.class, () -> operations.add("x:y"));
        assertTrue(PROFILE.commands().contactRules().residenceAllowed());
        assertFalse(PROFILE.commands().contactRules().residenceRequired());
    }

    @Test
    void greetingWithContactExtensionMatches() {
        assertEquals(ProfileMatch.success(), PROFILE.match(fullGreeting()));
        assertTrue(PROFILE.match(greeting("http://nic.kz/contact-ext-1.0")).compatible());
    }

    @Test
    void incompatibleGreetingListsEveryMissingCapability() {
        EppGreeting bare =
                new EppGreeting(
                        "x", Set.of("0.9"), Set.of("en"), Set.of(DomainWire.DOMAIN), Set.of());

        ProfileMatch match = PROFILE.match(bare);

        assertFalse(match.compatible());
        assertEquals(
                List.of(
                        "server does not advertise EPP 1.0",
                        "server does not advertise " + ContactWire.CONTACT,
                        "server does not advertise a supported contact-ext-1.0 URI"),
                match.reasons());
    }

    @Test
    void selectorChecksThePinnedProfileAndReportsTheCandidates() throws Exception {
        ProfileRegistry registry = ProfileRegistry.of(PROFILE);

        ProfileSelector.Selection selection =
                new ProfileSelector().select(fullGreeting(), registry, PROFILE);

        assertSame(PROFILE, selection.profile());
        assertEquals("v1", selection.report().selected());
        assertEquals("Selected EPP profile v1", selection.report().message());
        assertEquals(1, selection.report().candidates().size());
        assertTrue(selection.report().candidates().getFirst().compatible());
    }

    @Test
    void selectorRefusesAGreetingWithoutContactExtension() {
        ProfileRegistry registry = ProfileRegistry.of(PROFILE);

        ProfileSelectionException failure =
                assertThrows(
                        ProfileSelectionException.class,
                        () -> new ProfileSelector().select(greeting(), registry, PROFILE));

        assertTrue(failure.getMessage().contains("incompatible"), failure.getMessage());
        assertTrue(failure.getMessage().contains("contact-ext-1.0"), failure.getMessage());
    }

    @Test
    void loginUsesOneAdvertisedUriPerExtensionThenSecDns() {
        EppGreeting greeting =
                greeting(
                        "http://www.nic.kz/contact-ext-1.0",
                        ContactExtensionWire.NAMESPACE,
                        KZ_LAW_1,
                        "http://nic.kz/kz-law-ext-2.0",
                        "http://nic.kz/srvloc-1.0",
                        AccountWire.REQUEST_NAMESPACE,
                        StandardExtensions.SEC_DNS,
                        "urn:example:unknown-1.0");

        assertEquals(
                List.of(
                        ContactExtensionWire.NAMESPACE,
                        "http://nic.kz/kz-law-ext-2.0",
                        "http://nic.kz/srvloc-1.0",
                        AccountWire.REQUEST_NAMESPACE,
                        StandardExtensions.SEC_DNS),
                PROFILE.loginExtensionUris(greeting));
    }

    @Test
    void loginRequestsEveryAdvertisedStandardObject() {
        EppGreeting greeting =
                new EppGreeting(
                        "x",
                        Set.of("1.0"),
                        Set.of("en"),
                        Set.of(ContactWire.CONTACT, HostWire.HOST, "urn:example:obj-1.0"),
                        Set.of());

        assertEquals(
                List.of(ContactWire.CONTACT, HostWire.HOST), PROFILE.loginObjectUris(greeting));
    }

    @Test
    void advertisesAcceptsAnyAliasOfAnExtension() {
        assertTrue(Profile.advertises(greeting(KZ_LAW_1), Profile.KZ_LAW_EXTENSION_ALIASES));
        assertFalse(Profile.advertises(greeting(KZ_LAW_1), Profile.KZ_LAW_EXTENSION_2_ALIASES));
        assertEquals(LawExtensionWire.NAMESPACE, Profile.KZ_LAW_EXTENSION_ALIASES.getFirst());
    }

    @Test
    void helloIsWrappedInACommand() {
        String hello = PROFILE.helloRequest();

        assertTrue(hello.contains("command"), hello);
        assertTrue(hello.contains("hello"), hello);
        kz.kaznic.eppclient.profile.Profile asInterface = PROFILE;
        assertEquals(hello, asInterface.helloRequest());
    }
}
