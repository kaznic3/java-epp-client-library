package kz.kaznic.eppclient;

/**
 * One offending element from a {@code <value>} or {@code <extValue>} of an EPP result.
 *
 * <p>{@code element} is the qualified name as sent by the server, {@code value} its redacted text
 * and {@code reason} the optional server explanation. .KZ registry responses may omit the reason
 * and include the element directly in {@code extValue} without the RFC 5730 {@code <value>}
 * wrapper.
 *
 * @param element XML element or path associated with the error.
 * @param value Value reported by the server for the affected element.
 * @param reason Server explanation of the extended error.
 */
public record EppExtendedError(String element, String value, String reason) {
    /** Replaces null components with empty strings. */
    public EppExtendedError {
        element = element == null ? "" : element;
        value = value == null ? "" : value;
        reason = reason == null ? "" : reason;
    }
}
