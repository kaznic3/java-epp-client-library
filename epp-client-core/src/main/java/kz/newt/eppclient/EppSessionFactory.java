package kz.newt.eppclient;

import java.io.IOException;
import kz.newt.eppclient.internal.EppTransport;
import kz.newt.eppclient.profile.ProfileRegistry;
import kz.newt.eppclient.profile.ProfileSelector;
import kz.newt.eppclient.xml.GreetingParser;

/** Opens a transport and freezes the selected profile before login. */
public final class EppSessionFactory {
    private final ProfileRegistry profiles;
    private final ProfileSelector selector;

    public EppSessionFactory() {
        this(ProfileRegistry.discover(), new ProfileSelector());
    }

    public EppSessionFactory(ProfileRegistry profiles, ProfileSelector selector) {
        this.profiles = java.util.Objects.requireNonNull(profiles, "profiles");
        this.selector = java.util.Objects.requireNonNull(selector, "selector");
    }

    public EppClient open(EppClientConfig config) throws IOException {
        java.util.Objects.requireNonNull(config, "config");
        if (config.profile().automatic()) {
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
