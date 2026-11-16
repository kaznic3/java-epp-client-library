package kz.newt.eppclient.profile;

import java.util.List;

/**
 * Structured explanation of profile selection or refusal.
 *
 * @param greeting EPP greeting used to evaluate available profiles.
 * @param preference Selection preference applied to the greeting.
 * @param candidates Profiles considered during selection.
 * @param selected Profile selected from the compatible candidates, if any.
 * @param message Summary of the selection result.
 */
public record ProfileSelectionReport(
        EppGreeting greeting,
        ProfilePreference preference,
        List<Candidate> candidates,
        ProfileId selected,
        String message) {
    /**
     * Copies the candidate list.
     *
     * @throws NullPointerException if candidates is null or contains null
     */
    public ProfileSelectionReport {
        candidates = List.copyOf(candidates);
    }

    /**
     * Profile candidate and its compatibility result.
     *
     * @param id profile identifier evaluated for this greeting
     * @param compatible whether this profile can handle the greeting
     * @param reasons reasons recorded while evaluating the profile
     */
    public record Candidate(ProfileId id, boolean compatible, List<String> reasons) {
        /**
         * Copies the reasons.
         *
         * @throws NullPointerException if reasons is null or contains null
         */
        public Candidate {
            reasons = List.copyOf(reasons);
        }
    }
}
