package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.optional;
import static kz.newt.eppclient.command.EppValidation.required;

import java.time.Instant;

/** Complete RFC 3915 restore report. Mixed XML is intentionally represented as text. */
public record RgpRestoreReport(
        String preDeleteData,
        String postRestoreData,
        Instant deletionTime,
        Instant restoreTime,
        String restoreReason,
        String firstStatement,
        String secondStatement,
        String other) {
    public RgpRestoreReport {
        preDeleteData = required(preDeleteData, "RGP pre-delete data");
        postRestoreData = required(postRestoreData, "RGP post-restore data");
        if (deletionTime == null) throw new IllegalArgumentException("Enter RGP deletion time");
        if (restoreTime == null) throw new IllegalArgumentException("Enter RGP restore time");
        if (restoreTime.isBefore(deletionTime))
            throw new IllegalArgumentException("RGP restore time must not precede deletion time");
        restoreReason = required(restoreReason, "RGP restore reason");
        firstStatement = required(firstStatement, "first RGP statement");
        secondStatement = required(secondStatement, "second RGP statement");
        other = optional(other);
    }
}
