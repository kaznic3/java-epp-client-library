package kz.kaznic.eppclient.web.session;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import kz.kaznic.eppclient.EppWireExchange;
import kz.kaznic.eppclient.response.CheckResult;
import kz.kaznic.eppclient.response.ContactInfoResult;
import kz.kaznic.eppclient.response.CreatedResult;
import kz.kaznic.eppclient.response.DomainInfoResult;
import kz.kaznic.eppclient.response.HostInfoResult;

/**
 * Bounded identifiers collected from requests and typed responses in the current EPP session:
 * domain names, contact IDs and host names. Values populate the corresponding form suggestions,
 * remain in page memory and are cleared on logout.
 */
public final class SessionHandles {
    private static final int LIMIT = 60;

    private record Source(String command, String identifier, Object data) {}

    private final Deque<Source> history = new ArrayDeque<>();
    private final Set<String> domains = new LinkedHashSet<>();
    private final Set<String> contacts = new LinkedHashSet<>();
    private final Set<String> hosts = new LinkedHashSet<>();

    /** Adds identifiers learned from one exchange: the command target and the decoded reply. */
    public void observe(String command, String identifier, EppWireExchange<?> exchange) {
        history.addLast(
                new Source(
                        command == null ? "" : command,
                        identifier == null ? "" : identifier,
                        exchange == null ? null : exchange.reply().data()));
        while (history.size() > LIMIT) history.removeFirst();
        domains.clear();
        contacts.clear();
        hosts.clear();
        for (Source source : history) harvest(source);
    }

    public List<String> domains() {
        return List.copyOf(domains);
    }

    public List<String> contacts() {
        return List.copyOf(contacts);
    }

    public List<String> hosts() {
        return List.copyOf(hosts);
    }

    /** Clears all identifiers collected in the session. */
    public void clear() {
        history.clear();
        domains.clear();
        contacts.clear();
        hosts.clear();
    }

    private void harvest(Source source) {
        String command = source.command();
        if (command.startsWith("domain:")) {
            if (!source.identifier().isBlank()) add(domains, source.identifier());
            if (source.data() instanceof CheckResult check)
                check.items().forEach(item -> add(domains, item.id()));
            if (source.data() instanceof CreatedResult created) add(domains, created.id());
            if (source.data() instanceof DomainInfoResult info) {
                add(domains, info.name());
                info.nameservers().forEach(host -> add(hosts, host));
                info.subordinateHosts().forEach(host -> add(hosts, host));
            }
        } else if (command.startsWith("contact:")) {
            if (!source.identifier().isBlank()) add(contacts, source.identifier());
            if (source.data() instanceof CheckResult check)
                check.items().forEach(item -> add(contacts, item.id()));
            if (source.data() instanceof CreatedResult created) add(contacts, created.id());
            if (source.data() instanceof ContactInfoResult info) add(contacts, info.id());
        } else if (command.startsWith("host:")) {
            if (!source.identifier().isBlank()) add(hosts, source.identifier());
            if (source.data() instanceof CheckResult check)
                check.items().forEach(item -> add(hosts, item.id()));
            if (source.data() instanceof CreatedResult created) add(hosts, created.id());
            if (source.data() instanceof HostInfoResult info) add(hosts, info.name());
        }
    }

    /**
     * Keeps the newest LIMIT values; re-adding a value moves it to the end, so order is recency.
     */
    private static void add(Set<String> set, String value) {
        if (value == null || value.isBlank()) return;
        set.remove(value);
        set.add(value);
        while (set.size() > LIMIT) removeOldest(set);
    }

    private static void removeOldest(Set<String> set) {
        var iterator = set.iterator();
        if (iterator.hasNext()) {
            iterator.next();
            iterator.remove();
        }
    }
}
