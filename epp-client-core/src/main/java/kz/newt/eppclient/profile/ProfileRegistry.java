package kz.newt.eppclient.profile;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceLoader;

/** Immutable registry discovered from version modules on the classpath. */
public final class ProfileRegistry {
    private final Map<ProfileId, EppProfile> profiles;

    private ProfileRegistry(Collection<? extends EppProfile> values) {
        Map<ProfileId, EppProfile> indexed = new LinkedHashMap<>();
        for (EppProfile profile : values) {
            EppProfile previous = indexed.putIfAbsent(profile.id(), profile);
            if (previous != null)
                throw new IllegalArgumentException("Duplicate profile " + profile.id());
            for (EppProfile installed : indexed.values()) {
                if (installed != profile
                        && installed.id().family().equals(profile.id().family())
                        && installed.versionLabel().equals(profile.versionLabel())) {
                    throw new IllegalArgumentException(
                            "Duplicate profile label "
                                    + profile.id().family()
                                    + ":"
                                    + profile.versionLabel());
                }
            }
        }
        if (indexed.isEmpty()) throw new IllegalArgumentException("No EPP profiles are installed");
        profiles = Map.copyOf(indexed);
    }

    public static ProfileRegistry of(EppProfile... profiles) {
        return new ProfileRegistry(List.of(profiles));
    }

    public static ProfileRegistry discover() {
        List<EppProfile> discovered =
                ServiceLoader.load(EppProfileProvider.class).stream()
                        .map(ServiceLoader.Provider::get)
                        .map(EppProfileProvider::profile)
                        .toList();
        return new ProfileRegistry(discovered);
    }

    public Collection<EppProfile> profiles() {
        return profiles.values();
    }

    public Optional<EppProfile> find(ProfileId id) {
        EppProfile exact = profiles.get(id);
        if (exact != null) return Optional.of(exact);
        return profiles.values().stream()
                .filter(profile -> profile.id().family().equals(id.family()))
                .filter(profile -> profile.versionLabel().equals(id.version()))
                .findFirst();
    }
}
