package kz.newt.eppclient;

import java.util.Optional;

/** Typed response with redacted diagnostic XML only. */
public record EppReply<T>(EppResult result, T data, String redactedXml) {
    public EppReply {
        if (result == null) throw new IllegalArgumentException("result is required");
        redactedXml = redactedXml == null ? "" : redactedXml;
    }

    public boolean isSuccess() {
        return result.success();
    }

    public Optional<T> dataOptional() {
        return Optional.ofNullable(data);
    }
}
