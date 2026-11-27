package kz.newt.rdap;

import java.net.URI;
import java.time.Instant;

/**
 * Public lookup outcome without a raw response or registrant data.
 *
 * @param status outcome independent of EPP registration availability
 * @param domain record for FOUND, otherwise null
 * @param source queried public endpoint
 * @param fetchedAt time of this attempt
 */
public record DomainLookupResult(
        Status status, PublicDomainRecord domain, URI source, Instant fetchedAt) {
    /** Distinct lookup outcomes; NOT_FOUND does not establish registration availability. */
    public enum Status {
        /** A valid public domain record was returned. */
        FOUND,
        /** The public endpoint returned HTTP 404. */
        NOT_FOUND,
        /** The public endpoint returned HTTP 429. */
        RATE_LIMITED,
        /** The endpoint could not be reached or returned another unsuccessful status. */
        UNAVAILABLE,
        /** HTTP 200 did not contain a valid matching domain record. */
        INVALID_RESPONSE,
        /** Input is not one domain in the configured KazNIC zones. */
        INVALID_QUERY
    }
}
