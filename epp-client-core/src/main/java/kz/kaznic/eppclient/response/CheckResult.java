package kz.kaznic.eppclient.response;

import java.util.List;

/**
 * Availability entries returned by an EPP check command.
 *
 * @param items per-identifier availability results returned by the registry
 */
public record CheckResult(List<Availability> items) {
    /** Copies the availability entries into an immutable list. */
    public CheckResult {
        items = List.copyOf(items);
    }
}
