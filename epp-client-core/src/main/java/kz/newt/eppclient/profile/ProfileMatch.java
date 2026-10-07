package kz.newt.eppclient.profile;

import java.util.List;

/** Compatibility decision with operator-readable reasons. */
public record ProfileMatch(boolean compatible, List<String> reasons) {
    public ProfileMatch {
        reasons = List.copyOf(reasons);
    }

    public static ProfileMatch success() {
        return new ProfileMatch(true, List.of());
    }

    public static ProfileMatch incompatible(String... reasons) {
        return new ProfileMatch(false, List.of(reasons));
    }
}
