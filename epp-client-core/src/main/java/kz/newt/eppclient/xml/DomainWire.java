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
import java.util.stream.Stream;

/**
 * Handwritten JAXB models for RFC 5731 domain commands and responses. Every type has an explicit
 * name in the domain namespace: the defaults would collide with {@link ContactWire} in one JAXB
 * context.
 */
public final class DomainWire {
    public static final String DOMAIN = "urn:ietf:params:xml:ns:domain-1.0";

    private DomainWire() {}

    @XmlRootElement(name = "info", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainInfoRequest", namespace = DOMAIN)
    public static final class InfoRequest {
        @XmlElement(namespace = DOMAIN)
        public Name name;

        @XmlElement(name = "authInfo", namespace = DOMAIN)
        public AuthInfo auth;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainInfoName", namespace = DOMAIN)
    public static final class Name {
        @XmlAttribute public String hosts;

        @XmlValue public String value;

        public Name() {}

        public Name(String value, String hosts) {
            this.value = value;
            this.hosts = hosts;
        }
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainAuthInfo", namespace = DOMAIN)
    public static final class AuthInfo {
        @XmlElement(namespace = DOMAIN)
        public Password pw;

        public AuthInfo() {}

        public AuthInfo(String pw) {
            this.pw = new Password(pw, null);
        }
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainPassword", namespace = DOMAIN)
    public static final class Password {
        @XmlAttribute public String roid;

        @XmlValue public String value;

        public Password() {}

        public Password(String value, String roid) {
            this.value = value;
            this.roid = roid;
        }
    }

    @XmlRootElement(name = "infData", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainInfoData", namespace = DOMAIN)
    public static final class InfoData {
        @XmlElement(namespace = DOMAIN)
        public String name;

        @XmlElement(namespace = DOMAIN)
        public String roid;

        @XmlElement(name = "status", namespace = DOMAIN)
        public List<Status> statuses = new ArrayList<>();

        @XmlElement(namespace = DOMAIN)
        public String registrant;

        @XmlElement(name = "contact", namespace = DOMAIN)
        public List<Contact> contacts = new ArrayList<>();

        @XmlElement(namespace = DOMAIN)
        public Ns ns;

        @XmlElement(name = "host", namespace = DOMAIN)
        public List<String> hosts = new ArrayList<>();

        @XmlElement(name = "clID", namespace = DOMAIN)
        public String sponsoringClientId;

        @XmlElement(name = "crDate", namespace = DOMAIN)
        public String createdAt;

        @XmlElement(name = "upDate", namespace = DOMAIN)
        public String updatedAt;

        @XmlElement(name = "exDate", namespace = DOMAIN)
        public String expiresAt;

        @XmlAnyElement(lax = true)
        public List<Object> unknown = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainStatus", namespace = DOMAIN)
    public static final class Status {
        @XmlAttribute(name = "s")
        public String code;

        @XmlValue public String text;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainContact", namespace = DOMAIN)
    public static final class Contact {
        @XmlAttribute public String type;

        @XmlValue public String id;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainNs", namespace = DOMAIN)
    public static final class Ns {
        @XmlElement(name = "hostObj", namespace = DOMAIN)
        public List<String> hostObjects = new ArrayList<>();

        @XmlElement(name = "hostAttr", namespace = DOMAIN)
        public List<HostAttribute> hostAttributes = new ArrayList<>();

        public List<String> hostNames() {
            return Stream.concat(
                            hostObjects.stream(),
                            hostAttributes.stream().map(attribute -> attribute.hostName))
                    .filter(name -> name != null && !name.isBlank())
                    .map(String::trim)
                    .toList();
        }
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainHostAttr",
            namespace = DOMAIN,
            propOrder = {"hostName", "addresses"})
    public static final class HostAttribute {
        @XmlElement(namespace = DOMAIN)
        public String hostName;

        @XmlElement(name = "hostAddr", namespace = DOMAIN)
        public List<HostAttributeAddress> addresses = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainHostAttrAddress", namespace = DOMAIN)
    public static final class HostAttributeAddress {
        @XmlAttribute(name = "ip")
        public String ipVersion;

        @XmlValue public String value;
    }

    @XmlRootElement(name = "check", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainCheckRequest",
            namespace = DOMAIN,
            propOrder = {"names"})
    public static final class CheckRequest {
        @XmlElement(name = "name", namespace = DOMAIN)
        public List<String> names = new ArrayList<>();
    }

    @XmlRootElement(name = "chkData", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainCheckData",
            namespace = DOMAIN,
            propOrder = {"items"})
    public static final class CheckData {
        @XmlElement(name = "cd", namespace = DOMAIN)
        public List<CheckItem> items = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainCheckItem",
            namespace = DOMAIN,
            propOrder = {"name", "reason"})
    public static final class CheckItem {
        @XmlElement(name = "name", namespace = DOMAIN)
        public CheckName name;

        @XmlElement(name = "reason", namespace = DOMAIN)
        public String reason;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainCheckName", namespace = DOMAIN)
    public static final class CheckName {
        @XmlAttribute(name = "avail")
        public String available;

        @XmlValue public String value;
    }

    @XmlRootElement(name = "create", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainCreateRequest",
            namespace = DOMAIN,
            propOrder = {"name", "period", "ns", "registrant", "contacts", "auth"})
    public static final class CreateRequest {
        @XmlElement(name = "name", namespace = DOMAIN)
        public String name;

        @XmlElement(name = "period", namespace = DOMAIN)
        public Period period;

        @XmlElement(name = "ns", namespace = DOMAIN)
        public Ns ns;

        @XmlElement(name = "registrant", namespace = DOMAIN)
        public String registrant;

        @XmlElement(name = "contact", namespace = DOMAIN)
        public List<Contact> contacts = new ArrayList<>();

        @XmlElement(name = "authInfo", namespace = DOMAIN)
        public AuthInfo auth;
    }

    @XmlRootElement(name = "delete", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainDeleteRequest",
            namespace = DOMAIN,
            propOrder = {"name"})
    public static final class DeleteRequest {
        @XmlElement(name = "name", namespace = DOMAIN)
        public String name;
    }

    @XmlRootElement(name = "update", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainUpdateRequest",
            namespace = DOMAIN,
            propOrder = {"name", "add", "rem", "chg"})
    public static final class UpdateRequest {
        @XmlElement(name = "name", namespace = DOMAIN)
        public String name;

        @XmlElement(name = "add", namespace = DOMAIN)
        public ChangeSet add;

        @XmlElement(name = "rem", namespace = DOMAIN)
        public ChangeSet rem;

        @XmlElement(name = "chg", namespace = DOMAIN)
        public Change chg;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainChangeSet",
            namespace = DOMAIN,
            propOrder = {"ns", "contacts", "statuses"})
    public static final class ChangeSet {
        @XmlElement(name = "ns", namespace = DOMAIN)
        public Ns ns;

        @XmlElement(name = "contact", namespace = DOMAIN)
        public List<Contact> contacts = new ArrayList<>();

        @XmlElement(name = "status", namespace = DOMAIN)
        public List<Status> statuses = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainChange",
            namespace = DOMAIN,
            propOrder = {"registrant", "auth"})
    public static final class Change {
        @XmlElement(name = "registrant", namespace = DOMAIN)
        public String registrant;

        @XmlElement(name = "authInfo", namespace = DOMAIN)
        public AuthInfo auth;
    }

    @XmlRootElement(name = "renew", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainRenewRequest",
            namespace = DOMAIN,
            propOrder = {"name", "currentExpiration", "period"})
    public static final class RenewRequest {
        @XmlElement(name = "name", namespace = DOMAIN)
        public String name;

        @XmlElement(name = "curExpDate", namespace = DOMAIN)
        public String currentExpiration;

        @XmlElement(name = "period", namespace = DOMAIN)
        public Period period;
    }

    @XmlRootElement(name = "transfer", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainTransferRequest",
            namespace = DOMAIN,
            propOrder = {"name", "period", "auth"})
    public static final class TransferRequest {
        @XmlElement(name = "name", namespace = DOMAIN)
        public String name;

        @XmlElement(name = "period", namespace = DOMAIN)
        public Period period;

        @XmlElement(name = "authInfo", namespace = DOMAIN)
        public AuthInfo auth;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainPeriod", namespace = DOMAIN)
    public static final class Period {
        @XmlAttribute(name = "unit")
        public String unit = "y";

        @XmlValue public Integer value;
    }

    @XmlRootElement(name = "creData", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainCreateData",
            namespace = DOMAIN,
            propOrder = {"name", "createdAt", "expiresAt"})
    public static final class CreateData {
        @XmlElement(name = "name", namespace = DOMAIN)
        public String name;

        @XmlElement(name = "crDate", namespace = DOMAIN)
        public String createdAt;

        @XmlElement(name = "exDate", namespace = DOMAIN)
        public String expiresAt;
    }

    @XmlRootElement(name = "renData", namespace = DOMAIN)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "domainRenewData",
            namespace = DOMAIN,
            propOrder = {"name", "expiresAt"})
    public static final class RenewData {
        @XmlElement(name = "name", namespace = DOMAIN)
        public String name;

        @XmlElement(name = "exDate", namespace = DOMAIN)
        public String expiresAt;
    }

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
        @XmlElement(name = "name", namespace = DOMAIN)
        public String name;

        @XmlElement(name = "trStatus", namespace = DOMAIN)
        public String status;

        @XmlElement(name = "reID", namespace = DOMAIN)
        public String requestedBy;

        @XmlElement(name = "reDate", namespace = DOMAIN)
        public String requestedAt;

        @XmlElement(name = "acID", namespace = DOMAIN)
        public String actedBy;

        @XmlElement(name = "acDate", namespace = DOMAIN)
        public String actionDueAt;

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
        @XmlElement(name = "name", namespace = DOMAIN)
        public PanName name;

        @XmlElement(name = "paTRID", namespace = DOMAIN)
        public PanTransaction transaction;

        @XmlElement(name = "paDate", namespace = DOMAIN)
        public String date;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainPanName", namespace = DOMAIN)
    public static final class PanName {
        @XmlAttribute(name = "paResult")
        public String result;

        @XmlValue public String value;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "domainPanTransaction", namespace = DOMAIN)
    public static final class PanTransaction {
        @XmlElement(namespace = EppWire.EPP)
        public String clTRID;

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
