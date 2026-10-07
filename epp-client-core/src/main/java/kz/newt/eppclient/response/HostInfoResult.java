package kz.newt.eppclient.response;

import java.time.Instant;
import java.util.List;
import kz.newt.eppclient.command.HostAddress;

public record HostInfoResult(
        String name,
        String roid,
        List<String> statuses,
        List<HostAddress> addresses,
        String sponsoringClient,
        Instant createdAt,
        Instant updatedAt) {
    public HostInfoResult {
        statuses = List.copyOf(statuses);
        addresses = List.copyOf(addresses);
    }
}
