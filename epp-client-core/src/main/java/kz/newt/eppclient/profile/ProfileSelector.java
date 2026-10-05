package kz.newt.eppclient.profile;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Selects an explicitly pinned profile or the newest compatible installed profile. */
public final class ProfileSelector {
    public Selection select(
            EppGreeting greeting, ProfileRegistry registry, ProfilePreference preference)
            throws ProfileSelectionException {
        List<ProfileSelectionReport.Candidate> candidates = new ArrayList<>();
        List<EppProfile> compatible = new ArrayList<>();
        for (EppProfile profile : registry.profiles()) {
            ProfileMatch match = profile.match(greeting);
            candidates.add(
                    new ProfileSelectionReport.Candidate(
                            profile.id(), match.compatible(), match.reasons()));
            if (match.compatible()) compatible.add(profile);
        }
        candidates.sort(Comparator.comparing(candidate -> candidate.id().toString()));

        EppProfile selected;
        if (preference.automatic()) {
            int highestPriority =
                    compatible.stream()
                            .mapToInt(EppProfile::priority)
                            .max()
                            .orElse(Integer.MIN_VALUE);
            List<EppProfile> newest =
                    compatible.stream()
                            .filter(profile -> profile.priority() == highestPriority)
                            .toList();
            if (newest.size() > 1) {
                throw failure(
                        greeting,
                        preference,
                        candidates,
                        "Profile selection is ambiguous at priority " + highestPriority);
            }
            selected = newest.isEmpty() ? null : newest.getFirst();
        } else {
            selected =
                    registry.find(preference.pinned())
                            .filter(profile -> profile.match(greeting).compatible())
                            .orElse(null);
        }
        if (selected == null) {
            throw failure(
                    greeting,
                    preference,
                    candidates,
                    "No compatible EPP profile for preference " + preference);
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

    public record Selection(EppProfile profile, ProfileSelectionReport report) {}
}
