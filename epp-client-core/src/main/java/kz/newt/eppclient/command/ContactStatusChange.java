package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.optional;

import java.util.Objects;

/** Client-managed contact status with optional RFC 5733 reason text and language. */
public record ContactStatusChange(ContactStatus status, String reason, String language) {
    public ContactStatusChange {
        status = Objects.requireNonNull(status, "contact status");
        reason = optional(reason);
        language = optional(language);
        if (language != null && reason == null) {
            throw new IllegalArgumentException("Contact status language requires reason text");
        }
        if (language != null && !language.matches("[A-Za-z]{1,8}(-[A-Za-z0-9]{1,8})*")) {
            throw new IllegalArgumentException(
                    "Contact status language is not a valid language tag");
        }
    }

    public ContactStatusChange(ContactStatus status) {
        this(status, null, null);
    }
}
