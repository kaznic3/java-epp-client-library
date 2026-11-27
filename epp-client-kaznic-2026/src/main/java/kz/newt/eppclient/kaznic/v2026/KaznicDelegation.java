package kz.newt.eppclient.kaznic.v2026;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import kz.newt.eppclient.command.DomainHostAttribute;
import kz.newt.eppclient.command.DomainNames;
import kz.newt.eppclient.command.DomainUpdate;

/** Confirmed KazNIC delegation rule; zero-NS scenarios await a registry clarification. */
public final class KaznicDelegation {
    private KaznicDelegation() {}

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
     * @param names NS names; an empty collection preserves the existing zero-NS behavior
     * @throws IllegalArgumentException if exactly one distinct NS is supplied
     */
    public static void validate(Collection<String> names) {
        if (normalized(names).size() == 1)
            throw new IllegalArgumentException("KazNIC: для делегирования нужны два разных NS");
    }

    /**
     * Checks the resulting NS set after removal and addition, without issuing an EPP command.
     *
     * @param current current delegated names from a complete domain:info response
     * @param update intended delta
     * @return immutable resulting set, possibly empty pending zero-NS policy clarification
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
