package kz.kaznic.eppclient.profile.v1;

import kz.kaznic.eppclient.command.CommandExtension;

/**
 * kz-law-ext registration-purpose for domain:create and domain:update: the intended use of the
 * domain required by the Rules of registration of domain names in the Kazakhstan segment.
 *
 * @param text purpose in free text; trimmed, inner whitespace collapsed to single spaces
 */
public record RegistrationPurpose(String text) implements CommandExtension {
    /**
     * Trims the text and collapses inner whitespace.
     *
     * @throws IllegalArgumentException if the text is null or blank
     */
    public RegistrationPurpose {
        if (text == null || text.isBlank())
            throw new IllegalArgumentException("registration-purpose must not be blank");
        text = text.trim().replaceAll("\\s+", " ");
    }
}
