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

/** JAXB model of the RFC 3915 Registry Grace Period extension (rgp-1.0). */
public final class RgpWire {
    public static final String NAMESPACE = "urn:ietf:params:xml:ns:rgp-1.0";

    private RgpWire() {}

    @XmlRootElement(name = "update", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "rgpUpdate", namespace = NAMESPACE)
    public static final class Update {
        @XmlElement(namespace = NAMESPACE)
        public Restore restore;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "rgpRestore", namespace = NAMESPACE)
    public static final class Restore {
        @XmlAttribute public String op;

        @XmlElement(namespace = NAMESPACE)
        public Report report;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "rgpReport",
            namespace = NAMESPACE,
            propOrder = {
                "preData",
                "postData",
                "delTime",
                "resTime",
                "resReason",
                "statements",
                "other"
            })
    public static final class Report {
        @XmlElement(namespace = NAMESPACE)
        public String preData;

        @XmlElement(namespace = NAMESPACE)
        public String postData;

        @XmlElement(namespace = NAMESPACE)
        public String delTime;

        @XmlElement(namespace = NAMESPACE)
        public String resTime;

        @XmlElement(namespace = NAMESPACE)
        public String resReason;

        @XmlElement(name = "statement", namespace = NAMESPACE)
        public List<String> statements = new ArrayList<>();

        @XmlElement(namespace = NAMESPACE)
        public String other;
    }

    @XmlRootElement(name = "infData", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "rgpInfoData", namespace = NAMESPACE)
    public static final class InfoData {
        @XmlElement(name = "rgpStatus", namespace = NAMESPACE)
        public List<Status> statuses = new ArrayList<>();
    }

    @XmlRootElement(name = "upData", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "rgpUpdateData", namespace = NAMESPACE)
    public static final class UpdateData {
        @XmlElement(name = "rgpStatus", namespace = NAMESPACE)
        public List<Status> statuses = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "rgpStatus", namespace = NAMESPACE)
    public static final class Status {
        @XmlAttribute(name = "s")
        public String code;

        @XmlValue public String text;
    }

    static List<Class<?>> types() {
        return List.of(Update.class, InfoData.class, UpdateData.class);
    }
}
