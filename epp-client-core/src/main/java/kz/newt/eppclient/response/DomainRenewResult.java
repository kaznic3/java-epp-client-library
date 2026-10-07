package kz.newt.eppclient.response;

import java.time.Instant;

public record DomainRenewResult(String name, Instant expiresAt) {}
