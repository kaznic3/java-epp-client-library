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

/** JAXB model of the RFC 3915 Registry Grace Period extension (rgp-1.0). */
public final class RgpWire {
    /** RFC 3915 rgp-1.0 namespace. */
    public static final String NAMESPACE = "urn:ietf:params:xml:ns:rgp-1.0";

    private RgpWire() {}

    /** rgp:update extension of domain:update carrying a restore operation. */
    @XmlRootElement(name = "update", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "rgpUpdate", namespace = NAMESPACE)
    public static final class Update {
        /** Creates an empty payload for JAXB field binding. */
        public Update() {}

        /** Restore request or report. */
        @XmlElement(namespace = NAMESPACE)
        public Restore restore;
    }

    /** rgp:restore with its operation and, for a report, the report body. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "rgpRestore", namespace = NAMESPACE)
    public static final class Restore {
        /** Creates an empty payload for JAXB field binding. */
        public Restore() {}

        /** Restore operation: request or report. */
        @XmlAttribute public String op;

        /** Restore report; null for a restore request. */
        @XmlElement(namespace = NAMESPACE)
        public Report report;
    }

    /** RFC 3915 section 4.2.5 restore report. */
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
        /** Creates an empty payload for JAXB field binding. */
        public Report() {}

        /** Registration data before deletion. */
        @XmlElement(namespace = NAMESPACE)
        public String preData;

        /** Registration data at the time of the report. */
        @XmlElement(namespace = NAMESPACE)
        public String postData;

        /** Deletion timestamp in XML dateTime form. */
        @XmlElement(namespace = NAMESPACE)
        public String delTime;

        /** Restore request timestamp in XML dateTime form. */
        @XmlElement(namespace = NAMESPACE)
        public String resTime;

        /** Reason for restoring the domain. */
        @XmlElement(namespace = NAMESPACE)
        public String resReason;

        /** Mutable registrar statements; RFC 3915 requires two. */
        @XmlElement(name = "statement", namespace = NAMESPACE)
        public List<String> statements = new ArrayList<>();

        /** Optional supporting information; null omits the element. */
        @XmlElement(namespace = NAMESPACE)
        public String other;
    }

    /** rgp:infData returned with domain:info. */
    @XmlRootElement(name = "infData", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "rgpInfoData", namespace = NAMESPACE)
    public static final class InfoData {
        /** Creates an empty payload for JAXB field binding. */
        public InfoData() {}

        /** Mutable grace period statuses in XML order. */
        @XmlElement(name = "rgpStatus", namespace = NAMESPACE)
        public List<Status> statuses = new ArrayList<>();
    }

    /** rgp:upData returned after a restore operation. */
    @XmlRootElement(name = "upData", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "rgpUpdateData", namespace = NAMESPACE)
    public static final class UpdateData {
        /** Creates an empty payload for JAXB field binding. */
        public UpdateData() {}

        /** Mutable grace period statuses in XML order. */
        @XmlElement(name = "rgpStatus", namespace = NAMESPACE)
        public List<Status> statuses = new ArrayList<>();
    }

    /** One grace period status with optional text. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "rgpStatus", namespace = NAMESPACE)
    public static final class Status {
        /** Creates an empty payload for JAXB field binding. */
        public Status() {}

        /** Status value such as redemptionPeriod or pendingRestore. */
        @XmlAttribute(name = "s")
        public String code;

        /** Optional explanatory text returned by the registry. */
        @XmlValue public String text;
    }

    static List<Class<?>> types() {
        return List.of(Update.class, InfoData.class, UpdateData.class);
    }
}
