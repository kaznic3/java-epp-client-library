package kz.newt.eppclient.kaznic.v2026;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.xml.DomainWire;

/**
 * KazNIC poll_response_ext_1.0 payloads. They live in the RFC 5731 domain namespace although RFC
 * 5731 defines no chgData or delData element.
 */
public final class RegistryPollWire {
    private RegistryPollWire() {}

    /** Registry notice that the statuses of a domain changed. */
    @XmlRootElement(name = "chgData", namespace = DomainWire.DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "kaznicDomainChangeData",
            namespace = DomainWire.DOMAIN,
            propOrder = {"name", "opDate", "op"})
    public static final class ChangeData {
        /** Creates an empty payload for JAXB field binding. */
        public ChangeData() {}

        /** Domain name. */
        @XmlElement(namespace = DomainWire.DOMAIN)
        public String name;

        /** Time of the change in its original XML form. */
        @XmlElement(namespace = DomainWire.DOMAIN)
        public String opDate;

        /** Statuses added and removed by the registry. */
        @XmlElement(namespace = DomainWire.DOMAIN)
        public Operation op;
    }

    /** Status additions and removals of a change notice. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "kaznicDomainChangeOperation",
            namespace = DomainWire.DOMAIN,
            propOrder = {"add", "rem"})
    public static final class Operation {
        /** Creates an empty payload for JAXB field binding. */
        public Operation() {}

        /** Statuses set by the registry; null when none. */
        @XmlElement(namespace = DomainWire.DOMAIN)
        public Statuses add;

        /** Statuses cleared by the registry; null when none. */
        @XmlElement(namespace = DomainWire.DOMAIN)
        public Statuses rem;
    }

    /** List of domain statuses in a change notice. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "kaznicDomainChangeStatuses", namespace = DomainWire.DOMAIN)
    public static final class Statuses {
        /** Creates an empty list for JAXB field binding. */
        public Statuses() {}

        /** Mutable status entries in XML order. */
        @XmlElement(name = "status", namespace = DomainWire.DOMAIN)
        public List<DomainWire.Status> values = new ArrayList<>();
    }

    /** Registry notice that a domain was deleted. */
    @XmlRootElement(name = "delData", namespace = DomainWire.DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "kaznicDomainDeleteData",
            namespace = DomainWire.DOMAIN,
            propOrder = {"name", "opDate"})
    public static final class DeleteData {
        /** Creates an empty payload for JAXB field binding. */
        public DeleteData() {}

        /** Deleted domain name. */
        @XmlElement(namespace = DomainWire.DOMAIN)
        public String name;

        /** Time of the deletion in its original XML form. */
        @XmlElement(namespace = DomainWire.DOMAIN)
        public String opDate;
    }
}
