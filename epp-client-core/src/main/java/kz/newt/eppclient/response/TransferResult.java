package kz.newt.eppclient.response;

import java.time.Instant;

public record TransferResult(
        String id,
        String status,
        String requestedBy,
        Instant requestedAt,
        String actedBy,
        Instant actionDueAt,
        Instant expiresAt) {}
