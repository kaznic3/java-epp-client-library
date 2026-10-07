package kz.newt.eppclient.response;

import java.util.List;

public record CheckResult(List<Availability> items) {
    public CheckResult {
        items = List.copyOf(items);
    }
}
