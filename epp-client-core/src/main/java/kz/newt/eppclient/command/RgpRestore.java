package kz.newt.eppclient.command;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * RFC 3915 rgp:update for domain:update: a restore request for a domain in redemptionPeriod, or the
 * restore report that must follow it within the pendingRestore period.
 *
 * @param operation RGP restore action (request or report).
 * @param report Restore report required when {@code operation} is {@code REPORT}.
 */
public record RgpRestore(Operation operation, Report report) implements CommandExtension {
    public enum Operation {
        REQUEST("request"),
        REPORT("report");

        private final String wire;

        Operation(String wire) {
            this.wire = wire;
        }

        public String wire() {
            return wire;
        }
    }

    /**
     * RFC 3915 section 4.2.5 restore report. Up to two statements are required by the RFC.
     *
     * @param preData Domain data before deletion.
     * @param postData Domain data after restoration.
     * @param deletedAt Timestamp when the domain was deleted.
     * @param restoredAt Timestamp when the domain was restored.
     * @param reason Explanation for the restore request.
     * @param statements One or two statements required by RFC 3915.
     * @param other Additional free-text explanation, when supplied.
     */
    public record Report(
            String preData,
            String postData,
            Instant deletedAt,
            Instant restoredAt,
            String reason,
            List<String> statements,
            String other) {
        public Report {
            preData = CommandValidation.required(preData, "preData");
            postData = CommandValidation.required(postData, "postData");
            Objects.requireNonNull(deletedAt, "delTime");
            Objects.requireNonNull(restoredAt, "resTime");
            reason = CommandValidation.required(reason, "resReason");
            statements =
                    CommandValidation.copy(statements).stream()
                            .map(value -> CommandValidation.required(value, "statement"))
                            .toList();
            if (statements.isEmpty() || statements.size() > 2)
                throw new IllegalArgumentException("A restore report needs one or two statements");
            other = CommandValidation.optional(other);
        }
    }

    public RgpRestore {
        Objects.requireNonNull(operation, "operation");
        if ((operation == Operation.REPORT) != (report != null))
            throw new IllegalArgumentException("Only op=report carries a restore report");
    }

    public static RgpRestore request() {
        return new RgpRestore(Operation.REQUEST, null);
    }

    public static RgpRestore report(Report report) {
        return new RgpRestore(Operation.REPORT, report);
    }
}
