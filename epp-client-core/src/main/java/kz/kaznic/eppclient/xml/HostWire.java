package kz.kaznic.eppclient.xml;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import jakarta.xml.bind.annotation.XmlValue;
import java.util.ArrayList;
import java.util.List;

/** Handwritten JAXB model for RFC 5732 host payloads; null fields are omitted from XML. */
public final class HostWire {
    /** RFC 5732 host namespace. */
    public static final String HOST = "urn:ietf:params:xml:ns:host-1.0";

    private HostWire() {}

    /** Host availability query in XML name order. */
    @XmlRootElement(name = "check", namespace = HOST)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostCheckRequest",
            namespace = HOST,
            propOrder = {"names"})
    public static final class CheckRequest {
        /** Creates an empty payload for JAXB field binding. */
        public CheckRequest() {}

        /** Mutable host names to query. */
        @XmlElement(name = "name", namespace = HOST)
        public List<String> names = new ArrayList<>();
    }

    /** Registry availability results in XML order. */
    @XmlRootElement(name = "chkData", namespace = HOST)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostCheckData",
            namespace = HOST,
            propOrder = {"items"})
    public static final class CheckData {
        /** Creates an empty payload for JAXB field binding. */
        public CheckData() {}

        /** Mutable per-host availability results. */
        @XmlElement(name = "cd", namespace = HOST)
        public List<CheckItem> items = new ArrayList<>();
    }

    /** One host availability result and its optional explanation. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostCheckItem",
            namespace = HOST,
            propOrder = {"name", "reason"})
    public static final class CheckItem {
        /** Creates an empty payload for JAXB field binding. */
        public CheckItem() {}

        /** Checked host name with its availability flag. */
        @XmlElement(name = "name", namespace = HOST)
        public CheckName name;

        /** Optional registry explanation of unavailability. */
        @XmlElement(name = "reason", namespace = HOST)
        public String reason;
    }

    /** Host name qualified by the registry availability flag. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "hostCheckName", namespace = HOST)
    public static final class CheckName {
        /** Creates an empty payload for JAXB field binding. */
        public CheckName() {}

        /** Availability XML boolean in its original lexical form. */
        @XmlAttribute(name = "avail")
        public String available;

        /** Host name associated with the availability flag. */
        @XmlValue public String value;
    }

    /** Host information query. */
    @XmlRootElement(name = "info", namespace = HOST)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostInfoRequest",
            namespace = HOST,
            propOrder = {"name"})
    public static final class InfoRequest {
        /** Creates an empty payload for JAXB field binding. */
        public InfoRequest() {}

        /** Host name to query. */
        @XmlElement(name = "name", namespace = HOST)
        public String name;
    }

    /** Registry host information response. */
    @XmlRootElement(name = "infData", namespace = HOST)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostInfoData",
            namespace = HOST,
            propOrder = {
                "name",
                "roid",
                "statuses",
                "addresses",
                "sponsoringClient",
                "createdAt",
                "updatedAt"
            })
    public static final class InfoData {
        /** Creates an empty payload for JAXB field binding. */
        public InfoData() {}

        /** Host name returned by the registry. */
        @XmlElement(name = "name", namespace = HOST)
        public String name;

        /** Registry object identifier assigned to the host. */
        @XmlElement(name = "roid", namespace = HOST)
        public String roid;

        /** Mutable host status entries in XML order. */
        @XmlElement(name = "status", namespace = HOST)
        public List<Status> statuses = new ArrayList<>();

        /** Mutable host IP addresses in XML order. */
        @XmlElement(name = "addr", namespace = HOST)
        public List<Address> addresses = new ArrayList<>();

        /** Client identifier of the sponsoring registrar. */
        @XmlElement(name = "clID", namespace = HOST)
        public String sponsoringClient;

        /** Creation timestamp in its original XML text form. */
        @XmlElement(name = "crDate", namespace = HOST)
        public String createdAt;

        /** Update timestamp in its original XML text form. */
        @XmlElement(name = "upDate", namespace = HOST)
        public String updatedAt;
    }

    /** Host creation payload with optional addresses. */
    @XmlRootElement(name = "create", namespace = HOST)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostCreateRequest",
            namespace = HOST,
            propOrder = {"name", "addresses"})
    public static final class CreateRequest {
        /** Creates an empty payload for JAXB field binding. */
        public CreateRequest() {}

        /** Host name to create. */
        @XmlElement(name = "name", namespace = HOST)
        public String name;

        /** Mutable IP addresses assigned to the new host. */
        @XmlElement(name = "addr", namespace = HOST)
        public List<Address> addresses = new ArrayList<>();
    }

    /** Host creation response containing the name and creation date. */
    @XmlRootElement(name = "creData", namespace = HOST)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostCreateData",
            namespace = HOST,
            propOrder = {"name", "createdAt"})
    public static final class CreateData {
        /** Creates an empty payload for JAXB field binding. */
        public CreateData() {}

        /** Host name created by the registry. */
        @XmlElement(name = "name", namespace = HOST)
        public String name;

        /** Creation timestamp in its original XML text form. */
        @XmlElement(name = "crDate", namespace = HOST)
        public String createdAt;
    }

    /** Host deletion payload identifying the host to remove. */
    @XmlRootElement(name = "delete", namespace = HOST)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostDeleteRequest",
            namespace = HOST,
            propOrder = {"name"})
    public static final class DeleteRequest {
        /** Creates an empty payload for JAXB field binding. */
        public DeleteRequest() {}

        /** Host name to delete. */
        @XmlElement(name = "name", namespace = HOST)
        public String name;
    }

    /** Host update payload with add, remove and rename sections. */
    @XmlRootElement(name = "update", namespace = HOST)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostUpdateRequest",
            namespace = HOST,
            propOrder = {"name", "add", "rem", "chg"})
    public static final class UpdateRequest {
        /** Creates an empty payload for JAXB field binding. */
        public UpdateRequest() {}

        /** Current host name. */
        @XmlElement(name = "name", namespace = HOST)
        public String name;

        /** Addresses and statuses to add; null omits the add element. */
        @XmlElement(name = "add", namespace = HOST)
        public ChangeSet add;

        /** Addresses and statuses to remove; null omits the rem element. */
        @XmlElement(name = "rem", namespace = HOST)
        public ChangeSet rem;

        /** Replacement host name; null omits the chg element. */
        @XmlElement(name = "chg", namespace = HOST)
        public Change chg;
    }

    /** Address and status additions or removals in a host update. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostChangeSet",
            namespace = HOST,
            propOrder = {"addresses", "statuses"})
    public static final class ChangeSet {
        /** Creates an empty payload for JAXB field binding. */
        public ChangeSet() {}

        /** Mutable IP addresses in XML order. */
        @XmlElement(name = "addr", namespace = HOST)
        public List<Address> addresses = new ArrayList<>();

        /** Mutable host statuses in XML order. */
        @XmlElement(name = "status", namespace = HOST)
        public List<Status> statuses = new ArrayList<>();
    }

    /** Replacement host name in a host update. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostChange",
            namespace = HOST,
            propOrder = {"name"})
    public static final class Change {
        /** Creates an empty payload for JAXB field binding. */
        public Change() {}

        /** New host name. */
        @XmlElement(name = "name", namespace = HOST)
        public String name;
    }

    /** Host IP address qualified by its family. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "hostAddress", namespace = HOST)
    public static final class Address {
        /** Creates an IPv4 address value for JAXB field binding. */
        public Address() {}

        /** IP family attribute, v4 or v6; defaults to v4. */
        @XmlAttribute(name = "ip")
        public String ipVersion = "v4";

        /** Text representation of the IP address. */
        @XmlValue public String value;
    }

    /** Host status code with optional registry explanatory text. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "hostStatus", namespace = HOST)
    public static final class Status {
        /** Creates an empty payload for JAXB field binding. */
        public Status() {}

        /** RFC 5732 host status identifier carried by the s attribute. */
        @XmlAttribute(name = "s")
        public String code;

        /** Optional explanatory text returned by the registry. */
        @XmlValue public String value;
    }

    static List<Class<?>> types() {
        return List.of(
                CheckRequest.class,
                CheckData.class,
                InfoRequest.class,
                InfoData.class,
                CreateRequest.class,
                CreateData.class,
                DeleteRequest.class,
                UpdateRequest.class);
    }
}
