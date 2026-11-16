package kz.newt.eppclient.profile;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Resolves the explicitly configured profile and validates it against the greeting. */
public final class ProfileSelector {
    /** Creates a selector; it holds no state. */
    public ProfileSelector() {}

    /**
     * Selects the pinned profile after checking it against the greeting.
     *
     * @param greeting capabilities advertised by the server
     * @param registry installed profiles
     * @param preference application preference; it must pin a profile
     * @return selected profile and the report explaining the choice
     * @throws ProfileSelectionException if no profile is pinned, the pinned profile is not
     *     installed, or it is incompatible with the greeting
     */
    public Selection select(
            EppGreeting greeting, ProfileRegistry registry, ProfilePreference preference)
            throws ProfileSelectionException {
        List<ProfileSelectionReport.Candidate> candidates = new ArrayList<>();
        for (EppProfile profile : registry.profiles()) {
            ProfileMatch match = profile.match(greeting);
            candidates.add(
                    new ProfileSelectionReport.Candidate(
                            profile.id(), match.compatible(), match.reasons()));
        }
        candidates.sort(Comparator.comparing(candidate -> candidate.id().toString()));

        if (preference == null || preference.automatic()) {
            throw failure(greeting, preference, candidates, "Explicit server.profile is required");
        }
        EppProfile selected = registry.find(preference.pinned()).orElse(null);
        if (selected == null) {
            throw failure(
                    greeting,
                    preference,
                    candidates,
                    "Unknown EPP profile "
                            + preference
                            + "; installed profiles: "
                            + profiles(registry));
        }
        ProfileMatch match = selected.match(greeting);
        if (!match.compatible()) {
            throw failure(
                    greeting,
                    preference,
                    candidates,
                    "Profile "
                            + selected.versionLabel()
                            + " ("
                            + selected.id()
                            + ") is incompatible with the server: "
                            + String.join("; ", match.reasons()));
        }
        ProfileSelectionReport report =
                new ProfileSelectionReport(
                        greeting,
                        preference,
                        candidates,
                        selected.id(),
                        "Selected EPP profile " + selected.id());
        return new Selection(selected, report);
    }

    private static ProfileSelectionException failure(
            EppGreeting greeting,
            ProfilePreference preference,
            List<ProfileSelectionReport.Candidate> candidates,
            String message) {
        return new ProfileSelectionException(
                new ProfileSelectionReport(greeting, preference, candidates, null, message));
    }

    /**
     * The profile chosen for a server greeting and the report explaining the choice.
     *
     * @param profile profile used for the session
     * @param report greeting, preference and candidate profiles that led to the choice
     */
    public record Selection(EppProfile profile, ProfileSelectionReport report) {}

    private static String profiles(ProfileRegistry registry) {
        return registry.profiles().stream()
                .map(profile -> profile.versionLabel() + " (" + profile.id() + ")")
                .sorted()
                .toList()
                .toString();
    }
}
