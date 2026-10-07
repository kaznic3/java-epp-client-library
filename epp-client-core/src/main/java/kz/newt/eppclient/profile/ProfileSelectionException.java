package kz.newt.eppclient.profile;

import java.io.IOException;

/** Raised before login when no acceptable wire profile can be selected. */
public final class ProfileSelectionException extends IOException {
    private final ProfileSelectionReport report;

    public ProfileSelectionException(ProfileSelectionReport report) {
        super(report.message());
        this.report = report;
    }

    public ProfileSelectionReport report() {
        return report;
    }
}
