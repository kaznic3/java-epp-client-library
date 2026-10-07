package kz.newt.eppclient.response;

import java.time.Instant;

public record PollResult(
        int count, String messageId, String message, Instant queuedAt, String rawObjectXml) {}
