package kz.kaznic.eppclient.response;

import java.time.Instant;
import java.util.List;
import kz.kaznic.eppclient.command.HostAddress;

/**
 * Host data returned by host:info.
 *
 * @param name host name
 * @param roid repository object identifier assigned by the registry; empty when absent
 * @param statuses host status codes, such as {@code ok} or {@code linked}
 * @param addresses IPv4 and IPv6 addresses of the host
 * @param sponsoringClient identifier of the registrar that sponsors the host
 * @param createdAt creation time; null when the server omits it
 * @param updatedAt time of the last update; null when the host was never updated
 */
public record HostInfoResult(
        String name,
        String roid,
        List<String> statuses,
        List<HostAddress> addresses,
        String sponsoringClient,
        Instant createdAt,
        Instant updatedAt) {
    /**
     * Copies the status and address lists.
     *
     * @throws NullPointerException if a list is null or contains null
     */
    public HostInfoResult {
        statuses = List.copyOf(statuses);
        addresses = List.copyOf(addresses);
    }
}
