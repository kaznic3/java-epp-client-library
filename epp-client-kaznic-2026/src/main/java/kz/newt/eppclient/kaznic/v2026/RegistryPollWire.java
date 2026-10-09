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

    @XmlRootElement(name = "chgData", namespace = DomainWire.DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "kaznicDomainChangeData",
            namespace = DomainWire.DOMAIN,
            propOrder = {"name", "opDate", "op"})
    public static final class ChangeData {
        @XmlElement(namespace = DomainWire.DOMAIN)
        public String name;

        @XmlElement(namespace = DomainWire.DOMAIN)
        public String opDate;

        @XmlElement(namespace = DomainWire.DOMAIN)
        public Operation op;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "kaznicDomainChangeOperation",
            namespace = DomainWire.DOMAIN,
            propOrder = {"add", "rem"})
    public static final class Operation {
        @XmlElement(namespace = DomainWire.DOMAIN)
        public Statuses add;

        @XmlElement(namespace = DomainWire.DOMAIN)
        public Statuses rem;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "kaznicDomainChangeStatuses", namespace = DomainWire.DOMAIN)
    public static final class Statuses {
        @XmlElement(name = "status", namespace = DomainWire.DOMAIN)
        public List<DomainWire.Status> values = new ArrayList<>();
    }

    @XmlRootElement(name = "delData", namespace = DomainWire.DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "kaznicDomainDeleteData",
            namespace = DomainWire.DOMAIN,
            propOrder = {"name", "opDate"})
    public static final class DeleteData {
        @XmlElement(namespace = DomainWire.DOMAIN)
        public String name;

        @XmlElement(namespace = DomainWire.DOMAIN)
        public String opDate;
    }
}
