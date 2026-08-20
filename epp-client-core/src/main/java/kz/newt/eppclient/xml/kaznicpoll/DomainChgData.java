package kz.newt.eppclient.xml.kaznicpoll;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlValue;
import jakarta.xml.bind.annotation.adapters.XmlJavaTypeAdapter;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** {@code domain:chgData}: реестр изменил статусы домена. */
@XmlRootElement(name = "chgData")
@XmlAccessorType(XmlAccessType.FIELD)
public class DomainChgData {
    @XmlElement(name = "name")
    public String name;

    @XmlElement(name = "opDate")
    @XmlJavaTypeAdapter(InstantAdapter.class)
    public Instant operationDate;

    @XmlElement(name = "op")
    public Operation operation;

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class Operation {
        @XmlElement(name = "add")
        public StatusList added;

        @XmlElement(name = "rem")
        public StatusList removed;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class StatusList {
        @XmlElement(name = "status")
        public List<Status> statuses = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class Status {
        @XmlAttribute(name = "s")
        public String value;

        @XmlAttribute(name = "lang")
        public String language;

        @XmlValue public String reason;
    }
}
