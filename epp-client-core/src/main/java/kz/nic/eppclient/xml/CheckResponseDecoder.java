package kz.nic.eppclient.xml;

import static kz.nic.eppclient.xml.EppResponseValues.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import kz.nic.eppclient.EppClientException;
import kz.nic.eppclient.command.ContactCheck;
import kz.nic.eppclient.command.DomainCheck;
import kz.nic.eppclient.command.HostCheck;
import kz.nic.eppclient.response.Availability;
import kz.nic.eppclient.response.CheckResult;

/** Validates the identifiers and availability flags in standard check responses. */
final class CheckResponseDecoder {
    private CheckResponseDecoder() {}

    static CheckResult contactCheckResult(
            EppWire.Response response, ContactCheck command, boolean ignoreCase)
            throws EppClientException {
        var data = requiredData(response, ContactWire.CheckData.class);
        List<Availability> items = new ArrayList<>();
        for (var item : data.items) {
            if (item.id == null) throw new EppClientException("Missing contact check identifier");
            items.add(
                    new Availability(
                            requiredText(item.id.value, "contact id"),
                            availability(item.id.available),
                            text(item.reason)));
        }
        return checked(items, command.ids(), ignoreCase);
    }

    static CheckResult domainCheckResult(EppWire.Response response, DomainCheck command)
            throws EppClientException {
        var data = requiredData(response, DomainWire.CheckData.class);
        List<Availability> items = new ArrayList<>();
        for (var item : data.items) {
            if (item.name == null) throw new EppClientException("Missing domain check identifier");
            items.add(
                    new Availability(
                            requiredText(item.name.value, "domain name"),
                            availability(item.name.available),
                            text(item.reason)));
        }
        return checked(items, command.names(), true);
    }

    static CheckResult hostCheckResult(EppWire.Response response, HostCheck command)
            throws EppClientException {
        var data = requiredData(response, HostWire.CheckData.class);
        List<Availability> items = new ArrayList<>();
        for (var item : data.items) {
            if (item.name == null) throw new EppClientException("Missing host check identifier");
            items.add(
                    new Availability(
                            requiredText(item.name.value, "host name"),
                            availability(item.name.available),
                            text(item.reason)));
        }
        return checked(items, command.names(), true);
    }

    private static CheckResult checked(
            List<Availability> items, List<String> requested, boolean ignoreCase)
            throws EppClientException {
        Set<String> expected = new HashSet<>();
        for (String id : requested) expected.add(checkKey(id, ignoreCase));
        Set<String> received = new HashSet<>();
        for (Availability item : items) {
            String key = checkKey(item.id(), ignoreCase);
            if (!expected.contains(key) || !received.add(key))
                throw new EppClientException(
                        "Unexpected or duplicate check identifier: " + item.id());
        }
        if (!received.equals(expected))
            throw new EppClientException("Check response is missing requested identifiers");
        return new CheckResult(items);
    }

    private static String checkKey(String value, boolean ignoreCase) {
        return ignoreCase ? value.toLowerCase(Locale.ROOT) : value;
    }

    private static boolean availability(String value) throws EppClientException {
        return switch (text(value).trim()) {
            case "1", "true" -> true;
            case "0", "false" -> false;
            default -> throw new EppClientException("Missing or invalid avail attribute");
        };
    }
}
