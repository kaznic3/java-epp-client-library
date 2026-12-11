package kz.kaznic.eppclient.profile;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Resolves the explicitly configured profile and validates it against the greeting. */
public final class ProfileSelector {
    /** Creates a selector; it holds no state. */
    public ProfileSelector() {}

    /**
     * Checks the pinned profile against the greeting and reports every installed candidate.
     *
     * @param greeting capabilities advertised by the server
     * @param registry installed profiles, evaluated as candidates for the report
     * @param requested profile the application pinned; null is refused
     * @return selected profile and the report explaining the choice
     * @throws ProfileSelectionException if no profile is pinned or the pinned profile is
     *     incompatible with the greeting
     */
    public Selection select(EppGreeting greeting, ProfileRegistry registry, Profile requested)
            throws ProfileSelectionException {
        List<ProfileSelectionReport.Candidate> candidates = new ArrayList<>();
        for (Profile profile : registry.profiles()) {
            ProfileMatch match = profile.match(greeting);
            candidates.add(
                    new ProfileSelectionReport.Candidate(
                            profile.version(), match.compatible(), match.reasons()));
        }
        candidates.sort(Comparator.comparing(ProfileSelectionReport.Candidate::version));

        if (requested == null) {
            throw failure(greeting, null, candidates, "Explicit server.profile is required");
        }
        ProfileMatch match = requested.match(greeting);
        if (!match.compatible()) {
            throw failure(
                    greeting,
                    requested.version(),
                    candidates,
                    "Profile "
                            + requested.version()
                            + " is incompatible with the server: "
                            + String.join("; ", match.reasons()));
        }
        ProfileSelectionReport report =
                new ProfileSelectionReport(
                        greeting,
                        requested.version(),
                        candidates,
                        requested.version(),
                        "Selected EPP profile " + requested.version());
        return new Selection(requested, report);
    }

    private static ProfileSelectionException failure(
            EppGreeting greeting,
            String requested,
            List<ProfileSelectionReport.Candidate> candidates,
            String message) {
        return new ProfileSelectionException(
                new ProfileSelectionReport(greeting, requested, candidates, null, message));
    }

    /**
     * The profile chosen for a server greeting and the report explaining the choice.
     *
     * @param profile profile used for the session
     * @param report greeting, requested profile and candidates that led to the choice
     */
    public record Selection(Profile profile, ProfileSelectionReport report) {}
}
