package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.e164;
import static kz.newt.eppclient.command.EppValidation.optional;

/** RFC 5733 telephone number and optional {@code x} extension attribute. */
public record ContactPhone(String number, String extension) {
    public ContactPhone {
        number = e164(number, "telephone number", true);
        extension = optional(extension);
    }

    public ContactPhone(String number) {
        this(number, null);
    }
}
