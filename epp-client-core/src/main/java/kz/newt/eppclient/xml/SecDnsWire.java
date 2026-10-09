package kz.newt.eppclient.xml;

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
    public static final String NAMESPACE = "urn:ietf:params:xml:ns:secDNS-1.1";

    private SecDnsWire() {}

    @XmlRootElement(name = "create", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "secDnsCreate",
            namespace = NAMESPACE,
            propOrder = {"maxSigLife", "dsData", "keyData"})
    public static final class Create {
        @XmlElement(namespace = NAMESPACE)
        public Integer maxSigLife;

        @XmlElement(name = "dsData", namespace = NAMESPACE)
        public List<DsData> dsData = new ArrayList<>();

        @XmlElement(name = "keyData", namespace = NAMESPACE)
        public List<KeyData> keyData = new ArrayList<>();
    }

    @XmlRootElement(name = "infData", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "secDnsInfoData",
            namespace = NAMESPACE,
            propOrder = {"maxSigLife", "dsData", "keyData"})
    public static final class InfoData {
        @XmlElement(namespace = NAMESPACE)
        public Integer maxSigLife;

        @XmlElement(name = "dsData", namespace = NAMESPACE)
        public List<DsData> dsData = new ArrayList<>();

        @XmlElement(name = "keyData", namespace = NAMESPACE)
        public List<KeyData> keyData = new ArrayList<>();
    }

    @XmlRootElement(name = "update", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "secDnsUpdate",
            namespace = NAMESPACE,
            propOrder = {"rem", "add", "chg"})
    public static final class Update {
        @XmlAttribute public Boolean urgent;

        @XmlElement(namespace = NAMESPACE)
        public Remove rem;

        @XmlElement(namespace = NAMESPACE)
        public Add add;

        @XmlElement(namespace = NAMESPACE)
        public Change chg;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "secDnsRem",
            namespace = NAMESPACE,
            propOrder = {"all", "dsData", "keyData"})
    public static final class Remove {
        @XmlElement(namespace = NAMESPACE)
        public Boolean all;

        @XmlElement(name = "dsData", namespace = NAMESPACE)
        public List<DsData> dsData = new ArrayList<>();

        @XmlElement(name = "keyData", namespace = NAMESPACE)
        public List<KeyData> keyData = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "secDnsAdd",
            namespace = NAMESPACE,
            propOrder = {"dsData", "keyData"})
    public static final class Add {
        @XmlElement(name = "dsData", namespace = NAMESPACE)
        public List<DsData> dsData = new ArrayList<>();

        @XmlElement(name = "keyData", namespace = NAMESPACE)
        public List<KeyData> keyData = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "secDnsChg", namespace = NAMESPACE)
    public static final class Change {
        @XmlElement(namespace = NAMESPACE)
        public Integer maxSigLife;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "secDnsDsData",
            namespace = NAMESPACE,
            propOrder = {"keyTag", "alg", "digestType", "digest", "keyData"})
    public static final class DsData {
        @XmlElement(namespace = NAMESPACE)
        public Integer keyTag;

        @XmlElement(namespace = NAMESPACE)
        public Integer alg;

        @XmlElement(namespace = NAMESPACE)
        public Integer digestType;

        @XmlElement(namespace = NAMESPACE)
        public String digest;

        @XmlElement(namespace = NAMESPACE)
        public KeyData keyData;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "secDnsKeyData",
            namespace = NAMESPACE,
            propOrder = {"flags", "protocol", "alg", "pubKey"})
    public static final class KeyData {
        @XmlElement(namespace = NAMESPACE)
        public Integer flags;

        @XmlElement(namespace = NAMESPACE)
        public Integer protocol;

        @XmlElement(namespace = NAMESPACE)
        public Integer alg;

        @XmlElement(namespace = NAMESPACE)
        public String pubKey;
    }

    static List<Class<?>> types() {
        return List.of(Create.class, InfoData.class, Update.class);
    }
}
