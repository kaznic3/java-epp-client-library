package kz.newt.eppclient.kaznic.v2026;

import java.time.Instant;
import java.util.List;

/**
 * Registry-initiated poll messages of the KazNIC poll extension (poll_response_ext_1.0): status
 * changes and deletions made by the registry, delivered as domain:chgData and domain:delData.
 */
public sealed interface RegistryNotice {
    String domain();

    Instant operationDate();

    /** Statuses added or removed by the registry; added ones may carry a description. */
    record DomainChange(
            String domain, Instant operationDate, List<Status> added, List<Status> removed)
            implements RegistryNotice {
        public DomainChange {
            added = added == null ? List.of() : List.copyOf(added);
            removed = removed == null ? List.of() : List.copyOf(removed);
        }
    }

    record DomainDeletion(String domain, Instant operationDate) implements RegistryNotice {}

    record Status(String code, String description) {}
}
