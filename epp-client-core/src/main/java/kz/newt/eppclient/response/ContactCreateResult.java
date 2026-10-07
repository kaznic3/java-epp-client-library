package kz.newt.eppclient.response;

import java.time.Instant;

public record ContactCreateResult(String id, Instant createdAt) {}
