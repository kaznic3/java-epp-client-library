package kz.kaznic.eppclient.response;

import java.time.Instant;

/**
 * Identifier and creation time returned after a successful contact:create operation.
 *
 * @param id identifier assigned to the new contact
 * @param createdAt creation timestamp reported by the registry
 */
public record ContactCreateResult(String id, Instant createdAt) {}
