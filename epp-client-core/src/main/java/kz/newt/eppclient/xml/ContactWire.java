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
    public static final String EPP = "urn:ietf:params:xml:ns:epp-1.0";
    public static final String CONTACT = "urn:ietf:params:xml:ns:contact-1.0";

    private ContactWire() {}

    @XmlRootElement(name = "epp", namespace = EPP)
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Envelope {
        @XmlElement(namespace = EPP)
        public Command command;

        @XmlElement(namespace = EPP)
        public Response response;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Command {
        @XmlElement(namespace = EPP)
        public ObjectContainer create;

        @XmlElement(namespace = EPP)
        public ObjectContainer info;

        @XmlElement(namespace = EPP)
        public ObjectContainer delete;

        @XmlElement(namespace = EPP)
        public Extension extension;

        @XmlElement(namespace = EPP)
        public String clTRID;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class ObjectContainer {
        @XmlAnyElement(lax = true)
        public Object value;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Extension {
        @XmlAnyElement(lax = true)
        public List<Object> values = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Response {
        @XmlElement(namespace = EPP)
        public List<Result> result = new ArrayList<>();

        @XmlElement(namespace = EPP)
        public ObjectContainer resData;

        @XmlElement(namespace = EPP)
        public Extension extension;

        @XmlAnyElement(lax = true)
        public List<Object> unknown = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Result {
        @XmlAttribute public int code;

        @XmlElement(namespace = EPP)
        public String msg;

        @XmlAnyElement(lax = true)
        public List<Object> unknown = new ArrayList<>();
    }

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
        @XmlElement(namespace = CONTACT)
        public String pw;

        public AuthInfo() {}

        public AuthInfo(String pw) {
            this.pw = pw;
        }
    }
}
