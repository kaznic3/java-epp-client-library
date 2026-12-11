package kz.kaznic.eppclient.profile;

import java.util.List;

/**
 * Structured explanation of profile selection or refusal.
 *
 * @param greeting EPP greeting used to evaluate available profiles.
 * @param requested Version of the profile the application pinned, or null when none was set.
 * @param candidates Profiles considered during selection.
 * @param selected Version of the selected profile, or null when selection failed.
 * @param message Summary of the selection result.
 */
public record ProfileSelectionReport(
        EppGreeting greeting,
        String requested,
        List<Candidate> candidates,
        String selected,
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
     * @param version version of the profile evaluated for this greeting, such as v1
     * @param compatible whether this profile can handle the greeting
     * @param reasons reasons recorded while evaluating the profile
     */
    public record Candidate(String version, boolean compatible, List<String> reasons) {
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
