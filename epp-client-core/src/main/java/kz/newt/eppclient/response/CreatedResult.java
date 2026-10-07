package kz.newt.eppclient.response;

import java.time.Instant;

public record CreatedResult(String id, Instant createdAt, Instant expiresAt) {}
