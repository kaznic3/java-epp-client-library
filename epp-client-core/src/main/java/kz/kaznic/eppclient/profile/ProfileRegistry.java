package kz.kaznic.eppclient.profile;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceLoader;

/** Immutable registry discovered from version modules on the classpath. */
public final class ProfileRegistry {
    private final Map<String, Profile> profiles;

    private ProfileRegistry(Collection<? extends Profile> values) {
        Map<String, Profile> indexed = new LinkedHashMap<>();
        for (Profile profile : values) {
            for (String installed : indexed.keySet()) {
                if (installed.equalsIgnoreCase(profile.version())) {
                    throw new IllegalArgumentException(
                            "Duplicate profile version "
                                    + profile.version()
                                    + ": "
                                    + installed
                                    + " is already installed");
                }
            }
            indexed.put(profile.version(), profile);
        }
        if (indexed.isEmpty()) throw new IllegalArgumentException("No EPP profiles are installed");
        profiles = Collections.unmodifiableMap(indexed);
    }

    /**
     * Creates a registry from explicit profiles, mainly for embedding.
     *
     * @param profiles profiles with versions that differ ignoring case
     * @return registry
     * @throws IllegalArgumentException if no profiles are given or a version repeats ignoring case
     */
    public static ProfileRegistry of(Profile... profiles) {
        return new ProfileRegistry(List.of(profiles));
    }

    /**
     * Discovers profiles through {@link java.util.ServiceLoader}: a profile module lists its {@link
     * Profile} implementation in {@code META-INF/services/kz.kaznic.eppclient.profile.Profile}, and
     * the implementation needs a public no-argument constructor.
     *
     * @return registry of installed profiles
     * @throws IllegalArgumentException if none is installed or a version repeats ignoring case
     */
    public static ProfileRegistry discover() {
        List<Profile> discovered =
                ServiceLoader.load(Profile.class).stream()
                        .map(ServiceLoader.Provider::get)
                        .toList();
        return new ProfileRegistry(discovered);
    }

    /**
     * Returns the installed profiles.
     *
     * @return unmodifiable collection
     */
    public Collection<Profile> profiles() {
        return profiles.values();
    }

    /**
     * Finds the profile named by a configured setting, as decided by {@link Profile#matches}.
     *
     * @param setting version such as v1, in any case
     * @return first installed profile the setting names, or empty
     */
    public Optional<Profile> find(String setting) {
        return profiles.values().stream().filter(profile -> profile.matches(setting)).findFirst();
    }
}
