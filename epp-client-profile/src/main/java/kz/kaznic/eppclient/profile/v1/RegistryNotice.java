package kz.kaznic.eppclient.profile.v1;

import java.time.Instant;
import java.util.List;

/**
 * Registry-initiated poll messages of the registry poll extension (poll_response_ext_1.0): status
 * changes and deletions made by the registry, delivered as domain:chgData and domain:delData.
 */
public sealed interface RegistryNotice {
    /**
     * Returns the domain the registry acted on.
     *
     * @return domain name from the poll message
     */
    String domain();

    /**
     * Returns when the registry performed the operation.
     *
     * @return operation time from the poll message; null when absent or malformed
     */
    Instant operationDate();

    /**
     * Statuses added or removed by the registry; added ones may carry a description.
     *
     * @param domain domain whose statuses changed
     * @param operationDate when the registry changed them
     * @param added statuses the registry set
     * @param removed statuses the registry cleared
     */
    record DomainChange(
            String domain, Instant operationDate, List<Status> added, List<Status> removed)
            implements RegistryNotice {
        /** Copies the status lists, treating null as empty. */
        public DomainChange {
            added = added == null ? List.of() : List.copyOf(added);
            removed = removed == null ? List.of() : List.copyOf(removed);
        }
    }

    /**
     * The registry deleted the domain.
     *
     * @param domain deleted domain
     * @param operationDate when the registry deleted it
     */
    record DomainDeletion(String domain, Instant operationDate) implements RegistryNotice {}

    /**
     * One domain status in a registry change notice.
     *
     * @param code EPP status code, such as {@code serverHold}
     * @param description reason given by the registry; may be empty
     */
    record Status(String code, String description) {}
}
