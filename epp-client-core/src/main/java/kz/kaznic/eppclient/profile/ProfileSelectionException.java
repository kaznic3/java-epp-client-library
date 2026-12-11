package kz.kaznic.eppclient.profile;

import java.io.IOException;

/** Raised before login when no acceptable wire profile can be selected. */
public final class ProfileSelectionException extends IOException {
    /** Explanation of the refusal. */
    private final ProfileSelectionReport report;

    /**
     * Creates the exception with the report message.
     *
     * @param report non-null explanation of the refusal
     */
    public ProfileSelectionException(ProfileSelectionReport report) {
        super(report.message());
        this.report = report;
    }

    /**
     * Returns the structured explanation of the refusal.
     *
     * @return selection report without a selected profile
     */
    public ProfileSelectionReport report() {
        return report;
    }
}
