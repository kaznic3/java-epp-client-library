package kz.kaznic.eppclient;

import java.io.IOException;
import kz.kaznic.eppclient.internal.EppTransport;
import kz.kaznic.eppclient.profile.ProfileRegistry;
import kz.kaznic.eppclient.profile.ProfileSelector;
import kz.kaznic.eppclient.xml.GreetingParser;

/** Opens a transport and freezes the selected profile before login. */
public final class EppSessionFactory {
    private final ProfileRegistry profiles;
    private final ProfileSelector selector;

    /** Creates a factory using profiles discovered through {@link java.util.ServiceLoader}. */
    public EppSessionFactory() {
        this(ProfileRegistry.discover(), new ProfileSelector());
    }

    /**
     * Creates a factory with an explicit profile registry and selector.
     *
     * @param profiles non-null available profiles
     * @param selector non-null strategy that matches the greeting to a profile
     */
    public EppSessionFactory(ProfileRegistry profiles, ProfileSelector selector) {
        this.profiles = java.util.Objects.requireNonNull(profiles, "profiles");
        this.selector = java.util.Objects.requireNonNull(selector, "selector");
    }

    /**
     * Connects, reads the greeting and selects the configured profile; login is a separate step.
     *
     * @param config non-null connection settings with an explicit profile
     * @return session in state CONNECTED
     * @throws IllegalArgumentException if the configuration does not pin a profile
     * @throws kz.kaznic.eppclient.profile.ProfileSelectionException if the greeting is not
     *     compatible with the profile
     * @throws IOException if connecting, TLS or reading the greeting fails
     */
    public EppClient open(EppClientConfig config) throws IOException {
        java.util.Objects.requireNonNull(config, "config");
        if (config.profile() == null) {
            throw new IllegalArgumentException(
                    "Explicit server.profile is required before connecting");
        }
        EppTransport.Opened opened = EppTransport.open(config);
        try {
            var greeting = GreetingParser.parse(opened.greetingXml());
            var selection = selector.select(greeting, profiles, config.profile());
            return new EppClient(
                    config, opened.transport(), greeting, selection.profile(), selection.report());
        } catch (IOException | RuntimeException exception) {
            try {
                opened.transport().close();
            } catch (IOException closeFailure) {
                exception.addSuppressed(closeFailure);
            }
            throw exception;
        }
    }
}
