package kz.newt.eppclient.web.session;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import kz.newt.eppclient.command.DomainInfo;
import kz.newt.eppclient.command.DomainUpdate;
import kz.newt.eppclient.command.EppCommandFactory;
import kz.newt.eppclient.kaznic.v2026.KaznicDelegation;
import kz.newt.eppclient.response.DomainInfoResult;
import kz.newt.eppclient.xml.DomainWire;
import kz.newt.eppclient.xml.SecureXml;
import org.w3c.dom.Element;

/** Bounded, session-bound NS snapshots; never populated from local object history. */
final class DomainNsState {
    record Guard(Object session, String name, Set<String> snapshot, Set<String> result) {}

    private Object owner;
    private final LinkedHashMap<String, Set<String>> snapshots =
            new LinkedHashMap<>(16, .75f, true);

    synchronized void record(Object session, DomainInfo request, DomainInfoResult result) {
        bind(session);
        if (!request.name()
                .equals(
                        kz.newt.eppclient.command.DomainNames.normalize(
                                result.name(), "domain name")))
            throw new IllegalStateException("Ответ domain:info относится к другому домену");
        if (request.hosts() != DomainInfo.Hosts.ALL && request.hosts() != DomainInfo.Hosts.DEL)
            return;
        Set<String> names = new java.util.LinkedHashSet<>(result.nameservers());
        result.nameServerAttributes().forEach(host -> names.add(host.hostName()));
        if (snapshots.size() >= 256 && !snapshots.containsKey(request.name()))
            snapshots.remove(snapshots.firstEntry().getKey());
        // Replacing snapshot identity invalidates prepared commands even when the NS values match.
        snapshots.put(
                request.name(),
                java.util.Collections.unmodifiableSet(
                        new java.util.LinkedHashSet<>(
                                KaznicDelegation.names(List.copyOf(names), List.of()))));
    }

    synchronized Guard guard(Object session, DomainUpdate update) {
        bind(session);
        if (!changes(update)) return null;
        Set<String> current = snapshots.get(update.name());
        if (current == null)
            throw new IllegalStateException(
                    "Изменение NS требует предварительного domain:info с hosts=all или hosts=del для текущего домена.");
        return new Guard(
                session, update.name(), current, KaznicDelegation.afterUpdate(current, update));
    }

    synchronized void requireCurrent(Object session, Guard guard) {
        if (guard == null
                || owner != session
                || guard.session() != session
                || snapshots.get(guard.name()) != guard.snapshot())
            throw new IllegalStateException(
                    "Снимок NS или EPP-сеанс изменился. Требуется повторное получение domain:info и формирование команды.");
    }

    synchronized void clear() {
        snapshots.clear();
        owner = null;
    }

    synchronized void invalidate(String name) {
        snapshots.remove(name);
    }

    static boolean changes(DomainUpdate command) {
        return !command.addNameservers().isEmpty()
                || !command.removeNameservers().isEmpty()
                || !command.addHostAttributes().isEmpty()
                || !command.removeHostAttributes().isEmpty();
    }

    /** Applies the NS validation rule to manually edited XML immediately before submission. */
    synchronized void validateXml(
            Object session, EppCommandFactory factory, String action, String xml) {
        if (!"domain:create".equals(action) && !"domain:update".equals(action)) return;
        Element root = SecureXml.parse(xml).getDocumentElement();
        String local = "domain:create".equals(action) ? "create" : "update";
        Element operation = (Element) root.getElementsByTagNameNS(DomainWire.DOMAIN, local).item(0);
        if (operation == null) throw new IllegalArgumentException("Отсутствует команда домена");
        if ("create".equals(local)) {
            KaznicDelegation.validate(ns(operation));
            return;
        }
        String name =
                operation
                        .getElementsByTagNameNS(DomainWire.DOMAIN, "name")
                        .item(0)
                        .getTextContent();
        var update = factory.domainUpdate().name(name);
        boolean changed = false;
        for (String part : List.of("add", "rem")) {
            var containers = operation.getElementsByTagNameNS(DomainWire.DOMAIN, part);
            for (int i = 0; i < containers.getLength(); i++) {
                for (String host : ns((Element) containers.item(i))) {
                    changed = true;
                    if ("add".equals(part)) update.addNameserver(host);
                    else update.removeNameserver(host);
                }
            }
        }
        if (changed) guard(session, update.build());
    }

    private static List<String> ns(Element element) {
        java.util.ArrayList<String> names = new java.util.ArrayList<>();
        for (String local : List.of("hostObj", "hostName")) {
            var nodes = element.getElementsByTagNameNS(DomainWire.DOMAIN, local);
            for (int i = 0; i < nodes.getLength(); i++) names.add(nodes.item(i).getTextContent());
        }
        return names;
    }

    private void bind(Object session) {
        if (owner != session) {
            snapshots.clear();
            owner = session;
        }
    }
}
