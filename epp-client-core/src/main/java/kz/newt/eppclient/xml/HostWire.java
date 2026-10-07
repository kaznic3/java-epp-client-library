package kz.newt.eppclient.xml;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import jakarta.xml.bind.annotation.XmlValue;
import java.util.ArrayList;
import java.util.List;

public final class HostWire {
    public static final String HOST = "urn:ietf:params:xml:ns:host-1.0";

    private HostWire() {}

    @XmlRootElement(name = "check", namespace = HOST)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostCheckRequest",
            namespace = HOST,
            propOrder = {"names"})
    public static final class CheckRequest {
        @XmlElement(name = "name", namespace = HOST)
        public List<String> names = new ArrayList<>();
    }

    @XmlRootElement(name = "chkData", namespace = HOST)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostCheckData",
            namespace = HOST,
            propOrder = {"items"})
    public static final class CheckData {
        @XmlElement(name = "cd", namespace = HOST)
        public List<CheckItem> items = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostCheckItem",
            namespace = HOST,
            propOrder = {"name", "reason"})
    public static final class CheckItem {
        @XmlElement(name = "name", namespace = HOST)
        public CheckName name;

        @XmlElement(name = "reason", namespace = HOST)
        public String reason;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "hostCheckName", namespace = HOST)
    public static final class CheckName {
        @XmlAttribute(name = "avail")
        public String available;

        @XmlValue public String value;
    }

    @XmlRootElement(name = "info", namespace = HOST)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostInfoRequest",
            namespace = HOST,
            propOrder = {"name"})
    public static final class InfoRequest {
        @XmlElement(name = "name", namespace = HOST)
        public String name;
    }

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
        @XmlElement(name = "name", namespace = HOST)
        public String name;

        @XmlElement(name = "roid", namespace = HOST)
        public String roid;

        @XmlElement(name = "status", namespace = HOST)
        public List<Status> statuses = new ArrayList<>();

        @XmlElement(name = "addr", namespace = HOST)
        public List<Address> addresses = new ArrayList<>();

        @XmlElement(name = "clID", namespace = HOST)
        public String sponsoringClient;

        @XmlElement(name = "crDate", namespace = HOST)
        public String createdAt;

        @XmlElement(name = "upDate", namespace = HOST)
        public String updatedAt;
    }

    @XmlRootElement(name = "create", namespace = HOST)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostCreateRequest",
            namespace = HOST,
            propOrder = {"name", "addresses"})
    public static final class CreateRequest {
        @XmlElement(name = "name", namespace = HOST)
        public String name;

        @XmlElement(name = "addr", namespace = HOST)
        public List<Address> addresses = new ArrayList<>();
    }

    @XmlRootElement(name = "creData", namespace = HOST)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostCreateData",
            namespace = HOST,
            propOrder = {"name", "createdAt"})
    public static final class CreateData {
        @XmlElement(name = "name", namespace = HOST)
        public String name;

        @XmlElement(name = "crDate", namespace = HOST)
        public String createdAt;
    }

    @XmlRootElement(name = "delete", namespace = HOST)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostDeleteRequest",
            namespace = HOST,
            propOrder = {"name"})
    public static final class DeleteRequest {
        @XmlElement(name = "name", namespace = HOST)
        public String name;
    }

    @XmlRootElement(name = "update", namespace = HOST)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostUpdateRequest",
            namespace = HOST,
            propOrder = {"name", "add", "rem", "chg"})
    public static final class UpdateRequest {
        @XmlElement(name = "name", namespace = HOST)
        public String name;

        @XmlElement(name = "add", namespace = HOST)
        public ChangeSet add;

        @XmlElement(name = "rem", namespace = HOST)
        public ChangeSet rem;

        @XmlElement(name = "chg", namespace = HOST)
        public Change chg;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostChangeSet",
            namespace = HOST,
            propOrder = {"addresses", "statuses"})
    public static final class ChangeSet {
        @XmlElement(name = "addr", namespace = HOST)
        public List<Address> addresses = new ArrayList<>();

        @XmlElement(name = "status", namespace = HOST)
        public List<Status> statuses = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "hostChange",
            namespace = HOST,
            propOrder = {"name"})
    public static final class Change {
        @XmlElement(name = "name", namespace = HOST)
        public String name;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "hostAddress", namespace = HOST)
    public static final class Address {
        @XmlAttribute(name = "ip")
        public String ipVersion = "v4";

        @XmlValue public String value;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "hostStatus", namespace = HOST)
    public static final class Status {
        @XmlAttribute(name = "s")
        public String code;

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
