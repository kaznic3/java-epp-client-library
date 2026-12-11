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

/** Handwritten JAXB model of RFC 5733 contact payloads; the envelope is in {@link EppWire}. */
public final class ContactWire {
    /** RFC 5733 contact namespace. */
    public static final String CONTACT = "urn:ietf:params:xml:ns:contact-1.0";

    private ContactWire() {}

    /** Contact creation payload with postal and authorization data. */
    @XmlRootElement(name = "create", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "contactCreateRequest",
            namespace = CONTACT,
            propOrder = {"id", "postal", "voice", "fax", "email", "auth", "disclose"})
    public static final class CreateRequest {
        /** Creates an empty payload for JAXB field binding. */
        public CreateRequest() {}

        /** Value of the contact:id element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public String id;

        /** Mutable contact:postalInfo elements in XML sequence order. */
        @XmlElement(name = "postalInfo", namespace = CONTACT)
        public List<PostalInfo> postal = new ArrayList<>();

        /** Value of the contact:voice element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public Phone voice;

        /** Value of the contact:fax element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public Phone fax;

        /** Value of the contact:email element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public String email;

        /** Value of the contact:authInfo element; null omits this field from XML. */
        @XmlElement(name = "authInfo", namespace = CONTACT)
        public AuthInfo auth;

        /** Value of the contact:disclose element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public Disclose disclose;
    }

    /** RFC 5733 contact:disclose; typed entries come first, as the schema sequence requires. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "contactDisclose",
            namespace = CONTACT,
            propOrder = {"names", "orgs", "addrs", "voice", "fax", "email"})
    public static final class Disclose {
        /** Creates an empty payload for JAXB field binding. */
        public Disclose() {}

        /** XML boolean selecting disclosure or nondisclosure of the listed fields. */
        @XmlAttribute public String flag;

        /** Mutable contact:name elements in XML sequence order. */
        @XmlElement(name = "name", namespace = CONTACT)
        public List<TypedEmpty> names = new ArrayList<>();

        /** Mutable contact:org elements in XML sequence order. */
        @XmlElement(name = "org", namespace = CONTACT)
        public List<TypedEmpty> orgs = new ArrayList<>();

        /** Mutable contact:addr elements in XML sequence order. */
        @XmlElement(name = "addr", namespace = CONTACT)
        public List<TypedEmpty> addrs = new ArrayList<>();

        /** Value of the contact: element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public EppWire.Empty voice;

        /** Value of the contact: element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public EppWire.Empty fax;

        /** Value of the contact: element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public EppWire.Empty email;
    }

    /** Empty disclosure element qualified by international or localized postal type. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactDiscloseTyped", namespace = CONTACT)
    public static final class TypedEmpty {
        /** Postal representation type, normally int or loc. */
        @XmlAttribute public String type;

        /** Creates an empty value for JAXB field binding. */
        public TypedEmpty() {}

        /**
         * Creates a wire value without applying command validation.
         *
         * @param type postal representation type, normally int or loc
         */
        public TypedEmpty(String type) {
            this.type = type;
        }
    }

    /** Contact information request with optional authorization data. */
    @XmlRootElement(name = "info", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class InfoRequest {
        /** Creates an empty payload for JAXB field binding. */
        public InfoRequest() {}

        /** Value of the contact:id element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public String id;

        /** Value of the contact:authInfo element; null omits this field from XML. */
        @XmlElement(name = "authInfo", namespace = CONTACT)
        public AuthInfo auth;
    }

    /** Request to delete the identified contact. */
    @XmlRootElement(name = "delete", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class DeleteRequest {
        /** Creates an empty payload for JAXB field binding. */
        public DeleteRequest() {}

        /** Value of the contact:id element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public String id;
    }

    /** Registry creation response containing the contact identifier and creation date. */
    @XmlRootElement(name = "creData", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class CreateData {
        /** Creates an empty payload for JAXB field binding. */
        public CreateData() {}

        /** Value of the contact:id element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public String id;

        /** Value of the contact:crDate element; null omits this field from XML. */
        @XmlElement(name = "crDate", namespace = CONTACT)
        public String createdAt;
    }

    /** Contact information response preserving unmodeled child elements. */
    @XmlRootElement(name = "infData", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactInfoData", namespace = CONTACT)
    public static final class InfoData {
        /** Creates an empty payload for JAXB field binding. */
        public InfoData() {}

        /** Value of the contact:id element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public String id;

        /** Value of the contact:roid element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public String roid;

        /** Mutable contact:postalInfo elements in XML sequence order. */
        @XmlElement(name = "postalInfo", namespace = CONTACT)
        public List<PostalInfo> postal = new ArrayList<>();

        /** Value of the contact:voice element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public Phone voice;

        /** Value of the contact:fax element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public Phone fax;

        /** Value of the contact:email element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public String email;

        /** Mutable contact:status elements in XML sequence order. */
        @XmlElement(name = "status", namespace = CONTACT)
        public List<Status> statuses = new ArrayList<>();

        /** Value of the contact:clID element; null omits this field from XML. */
        @XmlElement(name = "clID", namespace = CONTACT)
        public String sponsoringClientId;

        /** Value of the contact:crDate element; null omits this field from XML. */
        @XmlElement(name = "crDate", namespace = CONTACT)
        public String createdAt;

        /** Value of the contact:upDate element; null omits this field from XML. */
        @XmlElement(name = "upDate", namespace = CONTACT)
        public String updatedAt;

        /** Unmodeled children retained as JAXB values or DOM elements. */
        @XmlAnyElement(lax = true)
        public List<Object> unknown = new ArrayList<>();
    }

    /** Contact name, organization and address in one postal representation. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = {"name", "organization", "addr"})
    public static final class PostalInfo {
        /** Creates an empty payload for JAXB field binding. */
        public PostalInfo() {}

        /** Postal representation type, normally int or loc. */
        @XmlAttribute public String type;

        /** Value of the contact:name element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public String name;

        /** Value of the contact:org element; null omits this field from XML. */
        @XmlElement(name = "org", namespace = CONTACT)
        public String organization;

        /** Value of the contact:addr element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public Address addr;
    }

    /** Postal address in RFC 5733 element order. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = {"streets", "city", "province", "postalCode", "country"})
    public static final class Address {
        /** Creates an empty payload for JAXB field binding. */
        public Address() {}

        /** Mutable contact:street elements in XML sequence order. */
        @XmlElement(name = "street", namespace = CONTACT)
        public List<String> streets = new ArrayList<>();

        /** Value of the contact:city element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public String city;

        /** Value of the contact:sp element; null omits this field from XML. */
        @XmlElement(name = "sp", namespace = CONTACT)
        public String province;

        /** Value of the contact:pc element; null omits this field from XML. */
        @XmlElement(name = "pc", namespace = CONTACT)
        public String postalCode;

        /** Value of the contact:cc element; null omits this field from XML. */
        @XmlElement(name = "cc", namespace = CONTACT)
        public String country;
    }

    /** E.164 telephone number with an optional extension. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Phone {
        /** Lexical value of the x XML attribute. */
        @XmlAttribute(name = "x")
        public String extension;

        /** E.164 number carried as element text. */
        @XmlValue public String number;

        /** Creates an empty value for JAXB field binding. */
        public Phone() {}

        /**
         * Creates a wire value without applying command validation.
         *
         * @param number E.164 phone number
         */
        public Phone(String number) {
            this.number = number;
        }
    }

    /** Authorization password or an explicit instruction to clear it. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class AuthInfo {
        /** Value of the contact:null element; null omits this field from XML. */
        @XmlElement(name = "null", namespace = CONTACT)
        public EppWire.Empty clear;

        /** Authorization password; sensitive data that must not enter logs. */
        @XmlElement(namespace = CONTACT)
        public String pw;

        /** Creates an empty value for JAXB field binding. */
        public AuthInfo() {}

        /**
         * Creates a wire value without applying command validation.
         *
         * @param pw authorization password; sensitive data
         */
        public AuthInfo(String pw) {
            this.pw = pw;
        }
    }

    /** Availability query containing contact identifiers. */
    @XmlRootElement(name = "check", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactCheckRequest", namespace = CONTACT)
    public static final class CheckRequest {
        /** Creates an empty payload for JAXB field binding. */
        public CheckRequest() {}

        /** Mutable contact:id elements in XML sequence order. */
        @XmlElement(name = "id", namespace = CONTACT)
        public List<String> ids = new ArrayList<>();
    }

    /** Availability results in registry order. */
    @XmlRootElement(name = "chkData", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactCheckData", namespace = CONTACT)
    public static final class CheckData {
        /** Creates an empty payload for JAXB field binding. */
        public CheckData() {}

        /** Mutable contact:cd elements in XML sequence order. */
        @XmlElement(name = "cd", namespace = CONTACT)
        public List<CheckItem> items = new ArrayList<>();
    }

    /** Availability result for one contact with an optional explanation. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactCheckItem", namespace = CONTACT)
    public static final class CheckItem {
        /** Creates an empty payload for JAXB field binding. */
        public CheckItem() {}

        /** Value of the contact:id element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public CheckId id;

        /** Value of the contact:reason element; null omits this field from XML. */
        @XmlElement(namespace = CONTACT)
        public String reason;
    }

    /** Contact identifier with its registry availability attribute. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactCheckId", namespace = CONTACT)
    public static final class CheckId {
        /** Creates an empty payload for JAXB field binding. */
        public CheckId() {}

        /** Lexical value of the avail XML attribute. */
        @XmlAttribute(name = "avail")
        public String available;

        /** Element text supplied by the registry. */
        @XmlValue public String value;
    }

    /** Contact update combining status additions, removals and replacement values. */
    @XmlRootElement(name = "update", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "contactUpdateRequest",
            namespace = CONTACT,
            propOrder = {"id", "add", "rem", "chg"})
    public static final class UpdateRequest {
        /** Creates an empty payload for JAXB field binding. */
        public UpdateRequest() {}

        /** Value of the contact:id element; null omits this field from XML. */
        @XmlElement(name = "id", namespace = CONTACT)
        public String id;

        /** Value of the contact:add element; null omits this field from XML. */
        @XmlElement(name = "add", namespace = CONTACT)
        public ChangeSet add;

        /** Value of the contact:rem element; null omits this field from XML. */
        @XmlElement(name = "rem", namespace = CONTACT)
        public ChangeSet rem;

        /** Value of the contact:chg element; null omits this field from XML. */
        @XmlElement(name = "chg", namespace = CONTACT)
        public Change chg;
    }

    /** Status entries to add or remove in a contact update. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "contactChangeSet",
            namespace = CONTACT,
            propOrder = {"statuses"})
    public static final class ChangeSet {
        /** Creates an empty payload for JAXB field binding. */
        public ChangeSet() {}

        /** Mutable contact:status elements in XML sequence order. */
        @XmlElement(name = "status", namespace = CONTACT)
        public List<Status> statuses = new ArrayList<>();
    }

    /** Contact status code with optional registry explanatory text. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactStatus", namespace = CONTACT)
    public static final class Status {
        /** Creates an empty payload for JAXB field binding. */
        public Status() {}

        /** Lexical value of the s XML attribute. */
        @XmlAttribute(name = "s")
        public String code;

        /** Element text supplied by the registry. */
        @XmlValue public String value;
    }

    /** Replacement contact values; null fields are omitted by JAXB. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "contactChange",
            namespace = CONTACT,
            propOrder = {"postalInfos", "voice", "fax", "email", "auth", "disclose"})
    public static final class Change {
        /** Creates an empty payload for JAXB field binding. */
        public Change() {}

        /** Value of the contact:disclose element; null omits this field from XML. */
        @XmlElement(name = "disclose", namespace = CONTACT)
        public Disclose disclose;

        /** Mutable contact:postalInfo elements in XML sequence order. */
        @XmlElement(name = "postalInfo", namespace = CONTACT)
        public List<PostalInfo> postalInfos = new ArrayList<>();

        /** Value of the contact:voice element; null omits this field from XML. */
        @XmlElement(name = "voice", namespace = CONTACT)
        public Phone voice;

        /** Value of the contact:fax element; null omits this field from XML. */
        @XmlElement(name = "fax", namespace = CONTACT)
        public Phone fax;

        /** Value of the contact:email element; null omits this field from XML. */
        @XmlElement(name = "email", namespace = CONTACT)
        public String email;

        /** Value of the contact:authInfo element; null omits this field from XML. */
        @XmlElement(name = "authInfo", namespace = CONTACT)
        public AuthInfo auth;
    }

    /** Transfer payload; the operation is carried by the enclosing EPP command. */
    @XmlRootElement(name = "transfer", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "contactTransferRequest",
            namespace = CONTACT,
            propOrder = {"id", "auth"})
    public static final class TransferRequest {
        /** Creates an empty payload for JAXB field binding. */
        public TransferRequest() {}

        /** Value of the contact:id element; null omits this field from XML. */
        @XmlElement(name = "id", namespace = CONTACT)
        public String id;

        /** Value of the contact:authInfo element; null omits this field from XML. */
        @XmlElement(name = "authInfo", namespace = CONTACT)
        public AuthInfo auth;
    }

    /** Transfer status and requesting and acting registrar metadata. */
    @XmlRootElement(name = "trnData", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "contactTransferData",
            namespace = CONTACT,
            propOrder = {"id", "status", "requestedBy", "requestedAt", "actedBy", "actionDueAt"})
    public static final class TransferData {
        /** Creates an empty payload for JAXB field binding. */
        public TransferData() {}

        /** Value of the contact:id element; null omits this field from XML. */
        @XmlElement(name = "id", namespace = CONTACT)
        public String id;

        /** Value of the contact:trStatus element; null omits this field from XML. */
        @XmlElement(name = "trStatus", namespace = CONTACT)
        public String status;

        /** Value of the contact:reID element; null omits this field from XML. */
        @XmlElement(name = "reID", namespace = CONTACT)
        public String requestedBy;

        /** Value of the contact:reDate element; null omits this field from XML. */
        @XmlElement(name = "reDate", namespace = CONTACT)
        public String requestedAt;

        /** Value of the contact:acID element; null omits this field from XML. */
        @XmlElement(name = "acID", namespace = CONTACT)
        public String actedBy;

        /** Value of the contact:acDate element; null omits this field from XML. */
        @XmlElement(name = "acDate", namespace = CONTACT)
        public String actionDueAt;
    }

    /** RFC 5733 3.3 pending action notification, delivered through the poll queue. */
    @XmlRootElement(name = "panData", namespace = CONTACT)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "contactPendingActionData",
            namespace = CONTACT,
            propOrder = {"id", "transaction", "date"})
    public static final class PanData {
        /** Creates an empty payload for JAXB field binding. */
        public PanData() {}

        /** Contact identifier with the success flag of the pending action. */
        @XmlElement(name = "id", namespace = CONTACT)
        public PanId id;

        /** Transaction identifiers of the original pending command. */
        @XmlElement(name = "paTRID", namespace = CONTACT)
        public PanTransaction transaction;

        /** Pending action completion timestamp in its original XML form. */
        @XmlElement(name = "paDate", namespace = CONTACT)
        public String date;
    }

    /** Contact identifier with the success flag of a completed pending action. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactPanId", namespace = CONTACT)
    public static final class PanId {
        /** Creates an empty payload for JAXB field binding. */
        public PanId() {}

        /** Pending action success XML boolean in its original lexical form. */
        @XmlAttribute(name = "paResult")
        public String result;

        /** Contact identifier associated with the pending action result. */
        @XmlValue public String value;
    }

    /** Client and server transaction identifiers for the original pending command. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "contactPanTransaction", namespace = CONTACT)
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
                CreateRequest.class,
                InfoRequest.class,
                DeleteRequest.class,
                CheckRequest.class,
                CreateData.class,
                InfoData.class,
                CheckData.class,
                UpdateRequest.class,
                TransferRequest.class,
                TransferData.class,
                PanData.class);
    }
}
