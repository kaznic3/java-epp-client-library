package kz.newt.eppclient.xml;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAnyElement;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import jakarta.xml.bind.annotation.XmlValue;
import java.util.ArrayList;
import java.util.List;

/** Small handwritten JAXB model for the EPP envelope and RFC 5733 contact payloads. */
public final class ContactWire {
    public static final String CONTACT = "urn:ietf:params:xml:ns:contact-1.0";

    private ContactWire() {}

    @XmlRootElement(name = "create", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class CreateRequest {
        @XmlElement(namespace = CONTACT)
        public String id;

        @XmlElement(name = "postalInfo", namespace = CONTACT)
        public List<PostalInfo> postal = new ArrayList<>();

        @XmlElement(namespace = CONTACT)
        public Phone voice;

        @XmlElement(namespace = CONTACT)
        public Phone fax;

        @XmlElement(namespace = CONTACT)
        public String email;

        @XmlElement(name = "authInfo", namespace = CONTACT)
        public AuthInfo auth;
    }

    @XmlRootElement(name = "info", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class InfoRequest {
        @XmlElement(namespace = CONTACT)
        public String id;

        @XmlElement(name = "authInfo", namespace = CONTACT)
        public AuthInfo auth;
    }

    @XmlRootElement(name = "delete", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class DeleteRequest {
        @XmlElement(namespace = CONTACT)
        public String id;
    }

    @XmlRootElement(name = "creData", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class CreateData {
        @XmlElement(namespace = CONTACT)
        public String id;

        @XmlElement(name = "crDate", namespace = CONTACT)
        public String createdAt;
    }

    @XmlRootElement(name = "infData", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactInfoData", namespace = CONTACT)
    public static final class InfoData {
        @XmlElement(namespace = CONTACT)
        public String id;

        @XmlElement(namespace = CONTACT)
        public String roid;

        @XmlElement(name = "postalInfo", namespace = CONTACT)
        public List<PostalInfo> postal = new ArrayList<>();

        @XmlElement(namespace = CONTACT)
        public Phone voice;

        @XmlElement(namespace = CONTACT)
        public Phone fax;

        @XmlElement(namespace = CONTACT)
        public String email;

        @XmlAnyElement(lax = true)
        public List<Object> unknown = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class PostalInfo {
        @XmlAttribute public String type;

        @XmlElement(namespace = CONTACT)
        public String name;

        @XmlElement(name = "org", namespace = CONTACT)
        public String organization;

        @XmlElement(namespace = CONTACT)
        public Address addr;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Address {
        @XmlElement(name = "street", namespace = CONTACT)
        public List<String> streets = new ArrayList<>();

        @XmlElement(namespace = CONTACT)
        public String city;

        @XmlElement(name = "sp", namespace = CONTACT)
        public String province;

        @XmlElement(name = "pc", namespace = CONTACT)
        public String postalCode;

        @XmlElement(name = "cc", namespace = CONTACT)
        public String country;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Phone {
        @XmlAttribute(name = "x")
        public String extension;

        @XmlValue public String number;

        public Phone() {}

        public Phone(String number) {
            this.number = number;
        }
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class AuthInfo {
        @XmlElement(name = "null", namespace = CONTACT)
        public EppWire.Empty clear;

        @XmlElement(namespace = CONTACT)
        public String pw;

        public AuthInfo() {}

        public AuthInfo(String pw) {
            this.pw = pw;
        }
    }

    @XmlRootElement(name = "check", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactCheckRequest", namespace = CONTACT)
    public static final class CheckRequest {
        @XmlElement(name = "id", namespace = CONTACT)
        public List<String> ids = new ArrayList<>();
    }

    @XmlRootElement(name = "chkData", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactCheckData", namespace = CONTACT)
    public static final class CheckData {
        @XmlElement(name = "cd", namespace = CONTACT)
        public List<CheckItem> items = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactCheckItem", namespace = CONTACT)
    public static final class CheckItem {
        @XmlElement(namespace = CONTACT)
        public CheckId id;

        @XmlElement(namespace = CONTACT)
        public String reason;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactCheckId", namespace = CONTACT)
    public static final class CheckId {
        @XmlAttribute(name = "avail")
        public String available;

        @XmlValue public String value;
    }

    @XmlRootElement(name = "update", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "contactUpdateRequest",
            namespace = CONTACT,
            propOrder = {"id", "add", "rem", "chg"})
    public static final class UpdateRequest {
        @XmlElement(name = "id", namespace = CONTACT)
        public String id;

        @XmlElement(name = "add", namespace = CONTACT)
        public ChangeSet add;

        @XmlElement(name = "rem", namespace = CONTACT)
        public ChangeSet rem;

        @XmlElement(name = "chg", namespace = CONTACT)
        public Change chg;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "contactChangeSet",
            namespace = CONTACT,
            propOrder = {"statuses"})
    public static final class ChangeSet {
        @XmlElement(name = "status", namespace = CONTACT)
        public List<Status> statuses = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactStatus", namespace = CONTACT)
    public static final class Status {
        @XmlAttribute(name = "s")
        public String code;

        @XmlValue public String value;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "contactChange",
            namespace = CONTACT,
            propOrder = {"postalInfos", "voice", "fax", "email", "auth"})
    public static final class Change {
        @XmlElement(name = "postalInfo", namespace = CONTACT)
        public List<PostalInfo> postalInfos = new ArrayList<>();

        @XmlElement(name = "voice", namespace = CONTACT)
        public Phone voice;

        @XmlElement(name = "fax", namespace = CONTACT)
        public Phone fax;

        @XmlElement(name = "email", namespace = CONTACT)
        public String email;

        @XmlElement(name = "authInfo", namespace = CONTACT)
        public AuthInfo auth;
    }

    @XmlRootElement(name = "transfer", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "contactTransferRequest",
            namespace = CONTACT,
            propOrder = {"id", "auth"})
    public static final class TransferRequest {
        @XmlElement(name = "id", namespace = CONTACT)
        public String id;

        @XmlElement(name = "authInfo", namespace = CONTACT)
        public AuthInfo auth;
    }

    @XmlRootElement(name = "trnData", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "contactTransferData",
            namespace = CONTACT,
            propOrder = {"id", "status", "requestedBy", "requestedAt", "actedBy", "actionDueAt"})
    public static final class TransferData {
        @XmlElement(name = "id", namespace = CONTACT)
        public String id;

        @XmlElement(name = "trStatus", namespace = CONTACT)
        public String status;

        @XmlElement(name = "reID", namespace = CONTACT)
        public String requestedBy;

        @XmlElement(name = "reDate", namespace = CONTACT)
        public String requestedAt;

        @XmlElement(name = "acID", namespace = CONTACT)
        public String actedBy;

        @XmlElement(name = "acDate", namespace = CONTACT)
        public String actionDueAt;
    }

    static List<Class<?>> types() {
        return List.of(
                CreateRequest.class,
                InfoRequest.class,
                DeleteRequest.class,
                CheckRequest.class,
                CreateData.class,
                InfoData.class,
                CheckData.class,
                UpdateRequest.class,
                TransferRequest.class,
                TransferData.class);
    }
}
