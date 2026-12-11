package kz.kaznic.eppclient.testing;

import java.util.List;
import java.util.Set;
import kz.kaznic.eppclient.command.ContactRules;
import kz.kaznic.eppclient.command.DefaultEppCommandFactory;
import kz.kaznic.eppclient.command.EppCommandFactory;
import kz.kaznic.eppclient.profile.EppGreeting;
import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.profile.ProfileMatch;
import kz.kaznic.eppclient.xml.AbstractEppCodec;
import kz.kaznic.eppclient.xml.ContactWire;
import kz.kaznic.eppclient.xml.DomainWire;
import kz.kaznic.eppclient.xml.EppCodec;
import kz.kaznic.eppclient.xml.HostWire;
import kz.kaznic.eppclient.xml.StandardExtensions;

/**
 * Minimal profile over the common RFC codec, for tests that must not depend on epp-client-profile.
 */
public final class TestProfile implements Profile {
    /** Version of {@link #DEFAULT}. */
    public static final String VERSION = "1";

    /** Shared instance of version 1, so that the codec is built once per test run. */
    public static final TestProfile DEFAULT = new TestProfile(VERSION, List.of());

    private final String version;
    private final List<String> incompatibilities;
    private final EppCommandFactory commands;
    private EppCodec codec;

    public TestProfile(String version, List<String> incompatibilities) {
        this.version = version;
        this.incompatibilities = List.copyOf(incompatibilities);
        commands = new DefaultEppCommandFactory(this, ContactRules.standard());
    }

    /** A profile that only reports itself; its codec is never used. */
    public static TestProfile of(String version, String... incompatibilities) {
        return new TestProfile(version, List.of(incompatibilities));
    }

    /** Greeting advertising domain, contact and host objects and the secDNS and RGP extensions. */
    public static EppGreeting greeting() {
        return new EppGreeting(
                "Test server",
                Set.of("1.0"),
                Set.of("en"),
                Set.of(DomainWire.DOMAIN, ContactWire.CONTACT, HostWire.HOST),
                Set.of(StandardExtensions.SEC_DNS, StandardExtensions.RGP));
    }

    @Override
    public String version() {
        return version;
    }

    @Override
    public int priority() {
        return 0;
    }

    @Override
    public ProfileMatch match(EppGreeting greeting) {
        return incompatibilities.isEmpty()
                ? ProfileMatch.success()
                : ProfileMatch.incompatible(incompatibilities.toArray(String[]::new));
    }

    @Override
    public EppCommandFactory commands() {
        return commands;
    }

    @Override
    public synchronized EppCodec codec() {
        // Built on first use: creating the JAXB context is the slow part.
        if (codec == null) codec = new AbstractEppCodec(this) {};
        return codec;
    }

    @Override
    public String toString() {
        return version;
    }
}
