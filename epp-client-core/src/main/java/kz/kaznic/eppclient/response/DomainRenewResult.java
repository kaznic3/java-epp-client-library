package kz.kaznic.eppclient.response;

import java.time.Instant;

/**
 * New expiration returned after a successful domain:renew.
 *
 * @param name renewed domain name
 * @param expiresAt expiration time after the renewal
 */
public record DomainRenewResult(String name, Instant expiresAt) {}
