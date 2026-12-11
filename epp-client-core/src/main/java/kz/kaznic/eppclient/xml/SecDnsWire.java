package kz.kaznic.eppclient.xml;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.ArrayList;
import java.util.List;

/** JAXB model of RFC 5910 (secDNS-1.1) create, update and info extension elements. */
public final class SecDnsWire {
    /** RFC 5910 secDNS-1.1 namespace. */
    public static final String NAMESPACE = "urn:ietf:params:xml:ns:secDNS-1.1";

    private SecDnsWire() {}

    /** secDNS:create extension of domain:create; uses either DS data or key data. */
    @XmlRootElement(name = "create", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "secDnsCreate",
            namespace = NAMESPACE,
            propOrder = {"maxSigLife", "dsData", "keyData"})
    public static final class Create {
        /** Creates an empty payload for JAXB field binding. */
        public Create() {}

        /** Requested maximum signature lifetime in seconds; null omits the element. */
        @XmlElement(namespace = NAMESPACE)
        public Integer maxSigLife;

        /** Mutable DS records in XML order. */
        @XmlElement(name = "dsData", namespace = NAMESPACE)
        public List<DsData> dsData = new ArrayList<>();

        /** Mutable DNSKEY records in XML order. */
        @XmlElement(name = "keyData", namespace = NAMESPACE)
        public List<KeyData> keyData = new ArrayList<>();
    }

    /** secDNS:infData returned with domain:info; values are not re-validated. */
    @XmlRootElement(name = "infData", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "secDnsInfoData",
            namespace = NAMESPACE,
            propOrder = {"maxSigLife", "dsData", "keyData"})
    public static final class InfoData {
        /** Creates an empty payload for JAXB field binding. */
        public InfoData() {}

        /** Maximum signature lifetime in seconds, when published. */
        @XmlElement(namespace = NAMESPACE)
        public Integer maxSigLife;

        /** Mutable DS records published for the domain. */
        @XmlElement(name = "dsData", namespace = NAMESPACE)
        public List<DsData> dsData = new ArrayList<>();

        /** Mutable DNSKEY records published for the domain. */
        @XmlElement(name = "keyData", namespace = NAMESPACE)
        public List<KeyData> keyData = new ArrayList<>();
    }

    /** secDNS:update extension of domain:update; removals precede additions in XML. */
    @XmlRootElement(name = "update", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "secDnsUpdate",
            namespace = NAMESPACE,
            propOrder = {"rem", "add", "chg"})
    public static final class Update {
        /** Creates an empty payload for JAXB field binding. */
        public Update() {}

        /** Urgent-processing attribute; null omits it. */
        @XmlAttribute public Boolean urgent;

        /** Records to remove, or all records; null omits the rem element. */
        @XmlElement(namespace = NAMESPACE)
        public Remove rem;

        /** Records to add; null omits the add element. */
        @XmlElement(namespace = NAMESPACE)
        public Add add;

        /** Replacement signature lifetime; null omits the chg element. */
        @XmlElement(namespace = NAMESPACE)
        public Change chg;
    }

    /** secDNS:rem: either all records or the listed DS and DNSKEY records. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "secDnsRem",
            namespace = NAMESPACE,
            propOrder = {"all", "dsData", "keyData"})
    public static final class Remove {
        /** Creates an empty payload for JAXB field binding. */
        public Remove() {}

        /** True removes all DNSSEC data; must not be combined with listed records. */
        @XmlElement(namespace = NAMESPACE)
        public Boolean all;

        /** Mutable DS records to remove. */
        @XmlElement(name = "dsData", namespace = NAMESPACE)
        public List<DsData> dsData = new ArrayList<>();

        /** Mutable DNSKEY records to remove. */
        @XmlElement(name = "keyData", namespace = NAMESPACE)
        public List<KeyData> keyData = new ArrayList<>();
    }

    /** secDNS:add: DS or DNSKEY records to add. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "secDnsAdd",
            namespace = NAMESPACE,
            propOrder = {"dsData", "keyData"})
    public static final class Add {
        /** Creates an empty payload for JAXB field binding. */
        public Add() {}

        /** Mutable DS records to add. */
        @XmlElement(name = "dsData", namespace = NAMESPACE)
        public List<DsData> dsData = new ArrayList<>();

        /** Mutable DNSKEY records to add. */
        @XmlElement(name = "keyData", namespace = NAMESPACE)
        public List<KeyData> keyData = new ArrayList<>();
    }

    /** secDNS:chg: replacement maximum signature lifetime. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "secDnsChg", namespace = NAMESPACE)
    public static final class Change {
        /** Creates an empty payload for JAXB field binding. */
        public Change() {}

        /** New maximum signature lifetime in seconds. */
        @XmlElement(namespace = NAMESPACE)
        public Integer maxSigLife;
    }

    /** secDNS:dsData: one DS record with optional embedded DNSKEY. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "secDnsDsData",
            namespace = NAMESPACE,
            propOrder = {"keyTag", "alg", "digestType", "digest", "keyData"})
    public static final class DsData {
        /** Creates an empty payload for JAXB field binding. */
        public DsData() {}

        /** Key tag of the referenced DNSKEY. */
        @XmlElement(namespace = NAMESPACE)
        public Integer keyTag;

        /** DNSSEC algorithm number. */
        @XmlElement(namespace = NAMESPACE)
        public Integer alg;

        /** Digest algorithm number. */
        @XmlElement(namespace = NAMESPACE)
        public Integer digestType;

        /** Hexadecimal digest of the DNSKEY. */
        @XmlElement(namespace = NAMESPACE)
        public String digest;

        /** DNSKEY the digest was computed from; null omits the element. */
        @XmlElement(namespace = NAMESPACE)
        public KeyData keyData;
    }

    /** secDNS:keyData: DNSKEY RDATA fields. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "secDnsKeyData",
            namespace = NAMESPACE,
            propOrder = {"flags", "protocol", "alg", "pubKey"})
    public static final class KeyData {
        /** Creates an empty payload for JAXB field binding. */
        public KeyData() {}

        /** DNSKEY flags, such as 256 for a ZSK or 257 for a KSK. */
        @XmlElement(namespace = NAMESPACE)
        public Integer flags;

        /** DNSKEY protocol value, always 3. */
        @XmlElement(namespace = NAMESPACE)
        public Integer protocol;

        /** DNSSEC algorithm number. */
        @XmlElement(namespace = NAMESPACE)
        public Integer alg;

        /** Base64-encoded public key. */
        @XmlElement(namespace = NAMESPACE)
        public String pubKey;
    }

    static List<Class<?>> types() {
        return List.of(Create.class, InfoData.class, Update.class);
    }
}
