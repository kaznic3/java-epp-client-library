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

    /**
     * Creates a registry from explicit profiles, mainly for tests and embedding.
     *
     * @param profiles profiles with unique identifiers and labels
     * @return registry
     * @throws IllegalArgumentException if no profiles are given or an identifier or label repeats
     */
    public static ProfileRegistry of(EppProfile... profiles) {
        return new ProfileRegistry(List.of(profiles));
    }

    /**
     * Discovers profiles through {@link java.util.ServiceLoader} and {@link EppProfileProvider}.
     *
     * @return registry of installed profiles
     * @throws IllegalArgumentException if none is installed or an identifier or label repeats
     */
    public static ProfileRegistry discover() {
        List<EppProfile> discovered =
                ServiceLoader.load(EppProfileProvider.class).stream()
                        .map(ServiceLoader.Provider::get)
                        .map(EppProfileProvider::profile)
                        .toList();
        return new ProfileRegistry(discovered);
    }

    /**
     * Returns the installed profiles.
     *
     * @return unmodifiable collection
     */
    public Collection<EppProfile> profiles() {
        return profiles.values();
    }

    /**
     * Finds a profile by exact identifier, then by family and version label.
     *
     * @param id identifier or family:label alias
     * @return matching profile, or empty
     */
    public Optional<EppProfile> find(ProfileId id) {
        EppProfile exact = profiles.get(id);
        if (exact != null) return Optional.of(exact);
        return profiles.values().stream()
                .filter(profile -> profile.id().family().equals(id.family()))
                .filter(profile -> profile.versionLabel().equals(id.version()))
                .findFirst();
    }
}
