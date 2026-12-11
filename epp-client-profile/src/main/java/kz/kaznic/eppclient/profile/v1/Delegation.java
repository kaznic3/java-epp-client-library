package kz.kaznic.eppclient.profile.v1;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import kz.kaznic.eppclient.command.DomainHostAttribute;
import kz.kaznic.eppclient.command.DomainNames;
import kz.kaznic.eppclient.command.DomainUpdate;

/**
 * .KZ delegation rule: a non-empty NS set needs at least two distinct names; an empty set is not
 * checked by the client.
 */
public final class Delegation {
    private Delegation() {}

    /**
     * Combines normalized hostObj and hostAttr names. Multiple addresses do not add NS identities.
     *
     * @param hostObjects hostObj names
     * @param attributes hostAttr names and addresses
     * @return distinct A-label names
     */
    public static Set<String> names(
            List<String> hostObjects, List<DomainHostAttribute> attributes) {
        Set<String> names = normalized(hostObjects);
        attributes.forEach(host -> names.add(DomainNames.normalize(host.hostName(), "nameserver")));
        return Set.copyOf(names);
    }

    /**
     * Requires at least two distinct names when delegation is nonempty.
     *
     * @param names NS names; an empty collection is accepted without checks
     * @throws IllegalArgumentException if exactly one distinct NS is supplied
     */
    public static void validate(Collection<String> names) {
        if (normalized(names).size() == 1)
            throw new IllegalArgumentException("Реестр .KZ: для делегирования нужны два разных NS");
    }

    /**
     * Checks the resulting NS set after removal and addition, without issuing an EPP command.
     *
     * @param current current delegated names from a complete domain:info response
     * @param update intended delta
     * @return immutable resulting set, possibly empty
     * @throws IllegalArgumentException if the final nonempty set has fewer than two NS
     */
    public static Set<String> afterUpdate(Collection<String> current, DomainUpdate update) {
        Set<String> result = normalized(current);
        result.removeAll(names(update.removeNameservers(), update.removeHostAttributes()));
        result.addAll(names(update.addNameservers(), update.addHostAttributes()));
        validate(result);
        return Set.copyOf(result);
    }

    private static Set<String> normalized(Collection<String> values) {
        Set<String> result = new LinkedHashSet<>();
        values.forEach(name -> result.add(DomainNames.normalize(name, "nameserver")));
        return result;
    }
}
