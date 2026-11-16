package kz.newt.rdap;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import kz.newt.eppclient.command.DomainNames;

/** Exact public lookups in .KZ and .ҚАЗ, with an explicit HTTPS source and a safe projection. */
public final class PublicDomainLookup {
    /** Default operator-configurable registry source. */
    public static final URI KAZNIC_BASE = URI.create("https://rdap.nic.kz/");

    /**
     * Transport seam for deterministic offline checks and alternative HTTP integration.
     * Implementations must preserve the configured HTTPS origin and a bounded request deadline.
     */
    @FunctionalInterface
    public interface Transport {
        /**
         * Obtains one exact domain response.
         *
         * @param asciiName validated A-label domain name
         * @return RDAP answer
         * @throws IOException on transport failure
         * @throws InterruptedException if cancelled
         */
        RdapClient.Response domain(String asciiName) throws IOException, InterruptedException;
    }

    private final URI base;
    private final Transport transport;

    /**
     * Creates a same-origin HTTPS lookup with one total deadline, including redirects.
     *
     * @param base explicit RDAP service root
     * @param timeout positive total timeout
     */
    public PublicDomainLookup(URI base, Duration timeout) {
        this(base, new RdapClient(base, timeout, true)::domain);
    }

    /**
     * Creates a lookup using an injected transport.
     *
     * @param base explicit HTTPS service root
     * @param transport bounded, same-origin transport
     */
    public PublicDomainLookup(URI base, Transport transport) {
        this.base = RdapUris.serviceBase(Objects.requireNonNull(base, "base"));
        this.transport = Objects.requireNonNull(transport, "transport");
    }

    /**
     * Normalizes an exact domain, rejecting URLs, controls, wildcards and names outside both zones.
     *
     * @param input user-supplied domain name
     * @return canonical A-label name
     * @throws IllegalArgumentException for invalid input
     */
    public static String normalize(String input) {
        if (input == null || input.codePoints().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Укажите доменное имя без управляющих символов");
        String name = DomainNames.normalize(input.trim(), "domain name");
        if (!DomainNames.isWithin(name, "kz") && !DomainNames.isWithin(name, "xn--80ao21a"))
            throw new IllegalArgumentException("Поиск поддерживает только .KZ и .ҚАЗ");
        return name;
    }

    /**
     * Obtains only public, allowlisted domain data. Transport failures remain distinct from 404.
     *
     * @param input Unicode or ASCII domain name
     * @return typed outcome, including invalid input and endpoint failures
     */
    public DomainLookupResult lookup(String input) {
        String name;
        try {
            name = normalize(input);
        } catch (IllegalArgumentException exception) {
            return outcome(DomainLookupResult.Status.INVALID_QUERY, null, base, Instant.now());
        }
        URI source = base.resolve("domain/" + name);
        Instant fetched = Instant.now();
        try {
            RdapClient.Response response = transport.domain(name);
            fetched = Instant.now();
            if (response.status() == 404)
                return outcome(DomainLookupResult.Status.NOT_FOUND, null, source, fetched);
            if (response.status() == 429)
                return outcome(DomainLookupResult.Status.RATE_LIMITED, null, source, fetched);
            if (response.status() != 200)
                return outcome(DomainLookupResult.Status.UNAVAILABLE, null, source, fetched);
            PublicDomainRecord record = project(name, response.json(), source, fetched);
            return outcome(DomainLookupResult.Status.FOUND, record, source, fetched);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return outcome(DomainLookupResult.Status.UNAVAILABLE, null, source, fetched);
        } catch (IOException exception) {
            return outcome(DomainLookupResult.Status.UNAVAILABLE, null, source, fetched);
        } catch (RuntimeException exception) {
            return outcome(DomainLookupResult.Status.INVALID_RESPONSE, null, source, fetched);
        }
    }

    private static DomainLookupResult outcome(
            DomainLookupResult.Status status, PublicDomainRecord record, URI source, Instant at) {
        return new DomainLookupResult(status, record, source, at);
    }

    private static PublicDomainRecord project(String name, Object json, URI source, Instant at) {
        Map<String, Object> root = Json.object(json);
        if (!"domain".equals(root.get("objectClassName")))
            throw new IllegalArgumentException("Expected domain object");
        String supplied = text(root.get("ldhName"));
        if (supplied.isEmpty()) supplied = text(root.get("unicodeName"));
        if (!name.equals(normalize(supplied)))
            throw new IllegalArgumentException("Response domain does not match query");
        List<String> statuses = new ArrayList<>();
        for (Object status : Json.array(root.get("status"))) {
            String value = text(status);
            if (!value.isEmpty()) statuses.add(value);
        }
        List<PublicDomainRecord.Event> events = new ArrayList<>();
        for (Object event : Json.array(root.get("events"))) {
            Map<String, Object> value = Json.object(event);
            String action = text(value.get("eventAction"));
            if (action.isEmpty()) continue;
            try {
                events.add(
                        new PublicDomainRecord.Event(
                                action, Instant.parse(text(value.get("eventDate")))));
            } catch (RuntimeException ignored) {
                // An absent or malformed date must not become an invented event.
            }
        }
        LinkedHashSet<String> nameservers = new LinkedHashSet<>();
        for (Object item : Json.array(root.get("nameservers"))) {
            String host = text(Json.object(item).get("ldhName"));
            if (host.isEmpty()) host = text(Json.object(item).get("unicodeName"));
            if (!host.isEmpty()) nameservers.add(DomainNames.normalize(host, "nameserver"));
        }
        String registrarName = "";
        String registrarId = "";
        for (Object item : Json.array(root.get("entities"))) {
            Map<String, Object> entity = Json.object(item);
            if (!Json.array(entity.get("roles")).contains("registrar")) continue;
            registrarId = text(entity.get("handle"));
            List<Object> vcard = Json.array(entity.get("vcardArray"));
            if (vcard.size() > 1)
                for (Object property : Json.array(vcard.get(1))) {
                    List<Object> tuple = Json.array(property);
                    if (tuple.size() >= 4 && "fn".equals(tuple.get(0)))
                        registrarName = text(tuple.get(3));
                }
            break;
        }
        Map<String, Object> dns = Json.object(root.get("secureDNS"));
        Boolean signed = dns.get("delegationSigned") instanceof Boolean value ? value : null;
        List<PublicDomainRecord.Ds> records = new ArrayList<>();
        for (Object item : Json.array(dns.get("dsData"))) {
            Map<String, Object> ds = Json.object(item);
            int tag = integer(ds.get("keyTag"), 65535);
            int algorithm = integer(ds.get("algorithm"), 255);
            int digestType = integer(ds.get("digestType"), 255);
            String digest = text(ds.get("digest"));
            if (!digest.matches("(?i)[0-9a-f]+") || (digest.length() & 1) != 0)
                throw new IllegalArgumentException("Invalid DS digest");
            var validated =
                    new kz.newt.eppclient.command.DsData(tag, algorithm, digestType, digest);
            records.add(
                    new PublicDomainRecord.Ds(
                            validated.keyTag(),
                            validated.algorithm(),
                            validated.digestType(),
                            validated.digest()));
        }
        return new PublicDomainRecord(
                name,
                DomainNames.toUnicode(name),
                statuses,
                events,
                List.copyOf(nameservers),
                signed,
                records,
                registrarName,
                registrarId,
                source,
                at);
    }

    private static int integer(Object value, int maximum) {
        int number = Integer.parseInt(String.valueOf(value));
        if (number < 0 || number > maximum) throw new IllegalArgumentException("Invalid DS number");
        return number;
    }

    private static String text(Object value) {
        if (!(value instanceof String string)) return "";
        // Prevent upstream strings from injecting WHOIS fields or terminal control sequences.
        return string.codePoints()
                .filter(c -> !Character.isISOControl(c))
                .limit(1024)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString()
                .trim();
    }
}
