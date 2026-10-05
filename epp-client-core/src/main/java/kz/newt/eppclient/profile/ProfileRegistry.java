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
        return Optional.ofNullable(profiles.get(id));
    }
}
