package kz.kaznic.eppclient.response;

import java.time.Instant;

/**
 * Object name and dates returned after a successful domain:create or host:create.
 *
 * @param id name of the created domain or host as the registry stored it
 * @param createdAt creation time reported by the registry
 * @param expiresAt domain expiration time; null for a host or when the server omits it
 */
public record CreatedResult(String id, Instant createdAt, Instant expiresAt) {}
