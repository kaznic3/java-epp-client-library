package kz.newt.eppclient;

/** Object value and human-readable reason from an EPP extValue element. */
public record EppExtendedError(String valueXml, String reason) {
}
