package kz.kaznic.eppclient.xml;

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
import java.util.stream.Stream;

/**
 * Handwritten JAXB models for RFC 5731 domain commands and responses. Every type has an explicit
 * name in the domain namespace: the defaults would collide with {@link ContactWire} in one JAXB
 * context.
 */
public final class DomainWire {
    /** RFC 5731 domain namespace. */
    public static final String DOMAIN = "urn:ietf:params:xml:ns:domain-1.0";

    private DomainWire() {}

    /** Domain information query with host selection and optional authorization. */
    @XmlRootElement(name = "info", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainInfoRequest", namespace = DOMAIN)
    public static final class InfoRequest {
        /** Creates an empty payload for JAXB field binding. */
        public InfoRequest() {}

        /** Domain name value represented by this payload. */
        @XmlElement(namespace = DOMAIN)
        public Name name;

        /** Authorization information; sensitive values must not enter logs. */
        @XmlElement(name = "authInfo", namespace = DOMAIN)
        public AuthInfo auth;
    }

    /** Domain name qualified by the requested host information selection. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainInfoName", namespace = DOMAIN)
    public static final class Name {
        /** Host selection: all, del, sub or none. */
        @XmlAttribute public String hosts;

        /** Domain name sent in the information query. */
        @XmlValue public String value;

        /** Creates an empty value for JAXB field binding. */
        public Name() {}

        /**
         * Creates an information query name without command validation.
         *
         * @param value domain name
         * @param hosts host selection attribute
         */
        public Name(String value, String hosts) {
            this.value = value;
            this.hosts = hosts;
        }
    }

    /** Domain authorization information containing a password element. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainAuthInfo", namespace = DOMAIN)
    public static final class AuthInfo {
        /** Authorization password and optional contact ROID; sensitive data. */
        @XmlElement(namespace = DOMAIN)
        public Password pw;

        /** Creates an empty value for JAXB field binding. */
        public AuthInfo() {}

        /**
         * Creates authorization information using the domain password without a contact ROID.
         *
         * @param pw authorization password; sensitive data
         */
        public AuthInfo(String pw) {
            this.pw = new Password(pw, null);
        }
    }

    /** Authorization password optionally referencing a contact by ROID. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainPassword", namespace = DOMAIN)
    public static final class Password {
        /** Contact ROID when the password authorizes through a contact. */
        @XmlAttribute public String roid;

        /** Authorization password; sensitive data that must not enter logs. */
        @XmlValue public String value;

        /** Creates an empty value for JAXB field binding. */
        public Password() {}

        /**
         * Creates a password value without command validation.
         *
         * @param value authorization password; sensitive data
         * @param roid contact ROID, or null when authorization belongs to the domain
         */
        public Password(String value, String roid) {
            this.value = value;
            this.roid = roid;
        }
    }

    /** Registry domain information response with unmodeled children preserved. */
    @XmlRootElement(name = "infData", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainInfoData", namespace = DOMAIN)
    public static final class InfoData {
        /** Creates an empty payload for JAXB field binding. */
        public InfoData() {}

        /** Domain name value represented by this payload. */
        @XmlElement(namespace = DOMAIN)
        public String name;

        /** Registry object identifier assigned to the domain. */
        @XmlElement(namespace = DOMAIN)
        public String roid;

        /** Mutable domain status entries in XML order. */
        @XmlElement(name = "status", namespace = DOMAIN)
        public List<Status> statuses = new ArrayList<>();

        /** Registrant contact identifier. */
        @XmlElement(namespace = DOMAIN)
        public String registrant;

        /** Mutable contact references with their domain roles. */
        @XmlElement(name = "contact", namespace = DOMAIN)
        public List<Contact> contacts = new ArrayList<>();

        /** Nameserver associations represented by host objects or host attributes. */
        @XmlElement(namespace = DOMAIN)
        public Ns ns;

        /** Names of subordinate host objects returned by the registry. */
        @XmlElement(name = "host", namespace = DOMAIN)
        public List<String> hosts = new ArrayList<>();

        /** Client identifier of the sponsoring registrar. */
        @XmlElement(name = "clID", namespace = DOMAIN)
        public String sponsoringClientId;

        /** Creation timestamp in its original XML text form. */
        @XmlElement(name = "crDate", namespace = DOMAIN)
        public String createdAt;

        /** Update timestamp in its original XML text form. */
        @XmlElement(name = "upDate", namespace = DOMAIN)
        public String updatedAt;

        /** Expiration timestamp in its original XML text form. */
        @XmlElement(name = "exDate", namespace = DOMAIN)
        public String expiresAt;

        /** Unmodeled children retained as JAXB values or DOM elements. */
        @XmlAnyElement(lax = true)
        public List<Object> unknown = new ArrayList<>();
    }

    /** Domain status code and optional registry explanatory text. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainStatus", namespace = DOMAIN)
    public static final class Status {
        /** Creates an empty payload for JAXB field binding. */
        public Status() {}

        /** RFC 5731 domain status identifier carried by the s attribute. */
        @XmlAttribute(name = "s")
        public String code;

        /** Optional explanatory text returned by the registry. */
        @XmlValue public String text;
    }

    /** Contact identifier qualified by its role in a domain. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainContact", namespace = DOMAIN)
    public static final class Contact {
        /** Creates an empty payload for JAXB field binding. */
        public Contact() {}

        /** Domain contact role, such as admin, billing or tech. */
        @XmlAttribute public String type;

        /** Referenced contact identifier. */
        @XmlValue public String id;
    }

    /** Nameserver container supporting host object names and host attributes. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainNs", namespace = DOMAIN)
    public static final class Ns {
        /** Creates an empty payload for JAXB field binding. */
        public Ns() {}

        /** Mutable nameserver host object references. */
        @XmlElement(name = "hostObj", namespace = DOMAIN)
        public List<String> hostObjects = new ArrayList<>();

        /** Mutable nameserver host attributes and glue addresses. */
        @XmlElement(name = "hostAttr", namespace = DOMAIN)
        public List<HostAttribute> hostAttributes = new ArrayList<>();

        /**
         * Combines host object names followed by host attribute names, omitting blank values.
         *
         * @return unmodifiable list of trimmed names; duplicates are retained
         */
        public List<String> hostNames() {
            return Stream.concat(
                            hostObjects.stream(),
                            hostAttributes.stream().map(attribute -> attribute.hostName))
                    .filter(name -> name != null && !name.isBlank())
                    .map(String::trim)
                    .toList();
        }
    }

    /** Nameserver name with optional glue addresses. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainHostAttr",
            namespace = DOMAIN,
            propOrder = {"hostName", "addresses"})
    public static final class HostAttribute {
        /** Creates an empty payload for JAXB field binding. */
        public HostAttribute() {}

        /** Nameserver name represented by this host attribute. */
        @XmlElement(namespace = DOMAIN)
        public String hostName;

        /** Mutable glue addresses in XML order. */
        @XmlElement(name = "hostAddr", namespace = DOMAIN)
        public List<HostAttributeAddress> addresses = new ArrayList<>();
    }

    /** Glue address qualified by its IP family. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainHostAttrAddress", namespace = DOMAIN)
    public static final class HostAttributeAddress {
        /** Creates an empty payload for JAXB field binding. */
        public HostAttributeAddress() {}

        /** IP family attribute, normally v4 or v6. */
        @XmlAttribute(name = "ip")
        public String ipVersion;

        /** Text representation of the glue IP address. */
        @XmlValue public String value;
    }

    /** Domain availability query in XML name order. */
    @XmlRootElement(name = "check", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainCheckRequest",
            namespace = DOMAIN,
            propOrder = {"names"})
    public static final class CheckRequest {
        /** Creates an empty payload for JAXB field binding. */
        public CheckRequest() {}

        /** Mutable domain names to query. */
        @XmlElement(name = "name", namespace = DOMAIN)
        public List<String> names = new ArrayList<>();
    }

    /** Registry availability results in XML order. */
    @XmlRootElement(name = "chkData", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainCheckData",
            namespace = DOMAIN,
            propOrder = {"items"})
    public static final class CheckData {
        /** Creates an empty payload for JAXB field binding. */
        public CheckData() {}

        /** Mutable per-domain availability results. */
        @XmlElement(name = "cd", namespace = DOMAIN)
        public List<CheckItem> items = new ArrayList<>();
    }

    /** One domain availability result and optional explanation. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainCheckItem",
            namespace = DOMAIN,
            propOrder = {"name", "reason"})
    public static final class CheckItem {
        /** Creates an empty payload for JAXB field binding. */
        public CheckItem() {}

        /** Domain name value represented by this payload. */
        @XmlElement(name = "name", namespace = DOMAIN)
        public CheckName name;

        /** Optional registry explanation of unavailability. */
        @XmlElement(name = "reason", namespace = DOMAIN)
        public String reason;
    }

    /** Domain name qualified by the registry availability flag. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainCheckName", namespace = DOMAIN)
    public static final class CheckName {
        /** Creates an empty payload for JAXB field binding. */
        public CheckName() {}

        /** Availability XML boolean in its original lexical form. */
        @XmlAttribute(name = "avail")
        public String available;

        /** Domain name associated with the availability flag. */
        @XmlValue public String value;
    }

    /** Domain registration payload with period, delegation and authorization data. */
    @XmlRootElement(name = "create", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainCreateRequest",
            namespace = DOMAIN,
            propOrder = {"name", "period", "ns", "registrant", "contacts", "auth"})
    public static final class CreateRequest {
        /** Creates an empty payload for JAXB field binding. */
        public CreateRequest() {}

        /** Domain name value represented by this payload. */
        @XmlElement(name = "name", namespace = DOMAIN)
        public String name;

        /** Optional registration duration. */
        @XmlElement(name = "period", namespace = DOMAIN)
        public Period period;

        /** Nameserver associations represented by host objects or host attributes. */
        @XmlElement(name = "ns", namespace = DOMAIN)
        public Ns ns;

        /** Registrant contact identifier. */
        @XmlElement(name = "registrant", namespace = DOMAIN)
        public String registrant;

        /** Mutable contact references with their domain roles. */
        @XmlElement(name = "contact", namespace = DOMAIN)
        public List<Contact> contacts = new ArrayList<>();

        /** Authorization information; sensitive values must not enter logs. */
        @XmlElement(name = "authInfo", namespace = DOMAIN)
        public AuthInfo auth;
    }

    /** Domain deletion payload identifying the domain to remove. */
    @XmlRootElement(name = "delete", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainDeleteRequest",
            namespace = DOMAIN,
            propOrder = {"name"})
    public static final class DeleteRequest {
        /** Creates an empty payload for JAXB field binding. */
        public DeleteRequest() {}

        /** Domain name value represented by this payload. */
        @XmlElement(name = "name", namespace = DOMAIN)
        public String name;
    }

    /** Domain update payload with add, remove and replacement sections. */
    @XmlRootElement(name = "update", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainUpdateRequest",
            namespace = DOMAIN,
            propOrder = {"name", "add", "rem", "chg"})
    public static final class UpdateRequest {
        /** Creates an empty payload for JAXB field binding. */
        public UpdateRequest() {}

        /** Domain name value represented by this payload. */
        @XmlElement(name = "name", namespace = DOMAIN)
        public String name;

        /** Associations and statuses to add. */
        @XmlElement(name = "add", namespace = DOMAIN)
        public ChangeSet add;

        /** Associations and statuses to remove. */
        @XmlElement(name = "rem", namespace = DOMAIN)
        public ChangeSet rem;

        /** Replacement domain values. */
        @XmlElement(name = "chg", namespace = DOMAIN)
        public Change chg;
    }

    /** Nameserver, contact and status additions or removals. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainChangeSet",
            namespace = DOMAIN,
            propOrder = {"ns", "contacts", "statuses"})
    public static final class ChangeSet {
        /** Creates an empty payload for JAXB field binding. */
        public ChangeSet() {}

        /** Nameserver associations represented by host objects or host attributes. */
        @XmlElement(name = "ns", namespace = DOMAIN)
        public Ns ns;

        /** Mutable contact references with their domain roles. */
        @XmlElement(name = "contact", namespace = DOMAIN)
        public List<Contact> contacts = new ArrayList<>();

        /** Mutable domain status entries in XML order. */
        @XmlElement(name = "status", namespace = DOMAIN)
        public List<Status> statuses = new ArrayList<>();
    }

    /** Replacement registrant and authorization information. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainChange",
            namespace = DOMAIN,
            propOrder = {"registrant", "auth"})
    public static final class Change {
        /** Creates an empty payload for JAXB field binding. */
        public Change() {}

        /** Registrant contact identifier. */
        @XmlElement(name = "registrant", namespace = DOMAIN)
        public String registrant;

        /** Authorization information; sensitive values must not enter logs. */
        @XmlElement(name = "authInfo", namespace = DOMAIN)
        public AuthInfo auth;
    }

    /** Renewal request containing the expected current expiration date. */
    @XmlRootElement(name = "renew", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainRenewRequest",
            namespace = DOMAIN,
            propOrder = {"name", "currentExpiration", "period"})
    public static final class RenewRequest {
        /** Creates an empty payload for JAXB field binding. */
        public RenewRequest() {}

        /** Domain name value represented by this payload. */
        @XmlElement(name = "name", namespace = DOMAIN)
        public String name;

        /** Expected current expiration date in XML date form. */
        @XmlElement(name = "curExpDate", namespace = DOMAIN)
        public String currentExpiration;

        /** Optional registration duration. */
        @XmlElement(name = "period", namespace = DOMAIN)
        public Period period;
    }

    /** Transfer payload; the action is carried by the enclosing EPP command. */
    @XmlRootElement(name = "transfer", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainTransferRequest",
            namespace = DOMAIN,
            propOrder = {"name", "period", "auth"})
    public static final class TransferRequest {
        /** Creates an empty payload for JAXB field binding. */
        public TransferRequest() {}

        /** Domain name value represented by this payload. */
        @XmlElement(name = "name", namespace = DOMAIN)
        public String name;

        /** Optional registration duration. */
        @XmlElement(name = "period", namespace = DOMAIN)
        public Period period;

        /** Authorization information; sensitive values must not enter logs. */
        @XmlElement(name = "authInfo", namespace = DOMAIN)
        public AuthInfo auth;
    }

    /** Registration duration and its year or month unit. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainPeriod", namespace = DOMAIN)
    public static final class Period {
        /** Creates an empty payload for JAXB field binding. */
        public Period() {}

        /** Duration unit: y for years or m for months; defaults to y. */
        @XmlAttribute(name = "unit")
        public String unit = "y";

        /** Number of units in the registration period. */
        @XmlValue public Integer value;
    }

    /** Domain creation response including creation and expiration timestamps. */
    @XmlRootElement(name = "creData", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainCreateData",
            namespace = DOMAIN,
            propOrder = {"name", "createdAt", "expiresAt"})
    public static final class CreateData {
        /** Creates an empty payload for JAXB field binding. */
        public CreateData() {}

        /** Domain name value represented by this payload. */
        @XmlElement(name = "name", namespace = DOMAIN)
        public String name;

        /** Creation timestamp in its original XML text form. */
        @XmlElement(name = "crDate", namespace = DOMAIN)
        public String createdAt;

        /** Expiration timestamp in its original XML text form. */
        @XmlElement(name = "exDate", namespace = DOMAIN)
        public String expiresAt;
    }

    /** Renewal response identifying the domain and its new expiration. */
    @XmlRootElement(name = "renData", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainRenewData",
            namespace = DOMAIN,
            propOrder = {"name", "expiresAt"})
    public static final class RenewData {
        /** Creates an empty payload for JAXB field binding. */
        public RenewData() {}

        /** Domain name value represented by this payload. */
        @XmlElement(name = "name", namespace = DOMAIN)
        public String name;

        /** Expiration timestamp in its original XML text form. */
        @XmlElement(name = "exDate", namespace = DOMAIN)
        public String expiresAt;
    }

    /** Registry transfer state, registrar identifiers and timestamps. */
    @XmlRootElement(name = "trnData", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainTransferData",
            namespace = DOMAIN,
            propOrder = {
                "name",
                "status",
                "requestedBy",
                "requestedAt",
                "actedBy",
                "actionDueAt",
                "expiresAt"
            })
    public static final class TransferData {
        /** Creates an empty payload for JAXB field binding. */
        public TransferData() {}

        /** Domain name value represented by this payload. */
        @XmlElement(name = "name", namespace = DOMAIN)
        public String name;

        /** Transfer status returned by the registry. */
        @XmlElement(name = "trStatus", namespace = DOMAIN)
        public String status;

        /** Client identifier of the requesting registrar. */
        @XmlElement(name = "reID", namespace = DOMAIN)
        public String requestedBy;

        /** Transfer request timestamp in its original XML form. */
        @XmlElement(name = "reDate", namespace = DOMAIN)
        public String requestedAt;

        /** Client identifier of the registrar acting on the transfer. */
        @XmlElement(name = "acID", namespace = DOMAIN)
        public String actedBy;

        /** Transfer action or deadline timestamp in its original XML form. */
        @XmlElement(name = "acDate", namespace = DOMAIN)
        public String actionDueAt;

        /** Expiration timestamp in its original XML text form. */
        @XmlElement(name = "exDate", namespace = DOMAIN)
        public String expiresAt;
    }

    /** RFC 5731 3.3 pending action notification, delivered through the poll queue. */
    @XmlRootElement(name = "panData", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainPendingActionData",
            namespace = DOMAIN,
            propOrder = {"name", "transaction", "date"})
    public static final class PanData {
        /** Creates an empty payload for JAXB field binding. */
        public PanData() {}

        /** Domain name value represented by this payload. */
        @XmlElement(name = "name", namespace = DOMAIN)
        public PanName name;

        /** Transaction identifiers of the original pending command. */
        @XmlElement(name = "paTRID", namespace = DOMAIN)
        public PanTransaction transaction;

        /** Pending action completion timestamp in its original XML form. */
        @XmlElement(name = "paDate", namespace = DOMAIN)
        public String date;
    }

    /** Domain name with the success flag of a completed pending action. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainPanName", namespace = DOMAIN)
    public static final class PanName {
        /** Creates an empty payload for JAXB field binding. */
        public PanName() {}

        /** Pending action success XML boolean in its original lexical form. */
        @XmlAttribute(name = "paResult")
        public String result;

        /** Domain name associated with the pending action result. */
        @XmlValue public String value;
    }

    /** Client and server transaction identifiers for the original pending command. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainPanTransaction", namespace = DOMAIN)
    public static final class PanTransaction {
        /** Creates an empty payload for JAXB field binding. */
        public PanTransaction() {}

        /** Client transaction identifier from the EPP namespace. */
        @XmlElement(namespace = EppWire.EPP)
        public String clTRID;

        /** Server transaction identifier from the EPP namespace. */
        @XmlElement(namespace = EppWire.EPP)
        public String svTRID;
    }

    static List<Class<?>> types() {
        return List.of(
                InfoRequest.class,
                InfoData.class,
                CheckRequest.class,
                CheckData.class,
                CreateRequest.class,
                DeleteRequest.class,
                UpdateRequest.class,
                RenewRequest.class,
                TransferRequest.class,
                CreateData.class,
                RenewData.class,
                TransferData.class,
                PanData.class);
    }
}
