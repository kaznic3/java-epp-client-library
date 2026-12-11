package kz.kaznic.eppclient.profile;

import java.util.List;

/**
 * Compatibility decision with operator-readable reasons.
 *
 * @param compatible Whether the profile is compatible with the EPP greeting.
 * @param reasons Reasons recorded while evaluating compatibility.
 */
public record ProfileMatch(boolean compatible, List<String> reasons) {
    /**
     * Copies the reasons into an immutable list.
     *
     * @throws NullPointerException if reasons is null or contains null
     */
    public ProfileMatch {
        reasons = List.copyOf(reasons);
    }

    /**
     * Creates a compatible decision without reasons.
     *
     * @return compatible match
     */
    public static ProfileMatch success() {
        return new ProfileMatch(true, List.of());
    }

    /**
     * Creates an incompatible decision.
     *
     * @param reasons operator-readable explanations
     * @return incompatible match
     */
    public static ProfileMatch incompatible(String... reasons) {
        return new ProfileMatch(false, List.of(reasons));
    }
}
