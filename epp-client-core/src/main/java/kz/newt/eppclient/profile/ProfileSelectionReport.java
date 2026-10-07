package kz.newt.eppclient.profile;

import java.util.List;

/** Structured explanation of profile selection or refusal. */
public record ProfileSelectionReport(
        EppGreeting greeting,
        ProfilePreference preference,
        List<Candidate> candidates,
        ProfileId selected,
        String message) {
    public ProfileSelectionReport {
        candidates = List.copyOf(candidates);
    }

    public record Candidate(ProfileId id, boolean compatible, List<String> reasons) {
        public Candidate {
            reasons = List.copyOf(reasons);
        }
    }
}
