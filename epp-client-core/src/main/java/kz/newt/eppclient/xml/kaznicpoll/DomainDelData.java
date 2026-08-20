package kz.newt.eppclient.xml.kaznicpoll;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import java.time.Instant;

/** {@code domain:delData}: домен удалён реестром. */
@XmlRootElement(name = "delData")
@XmlAccessorType(XmlAccessType.FIELD)
public class DomainDelData {
    @XmlElement(name = "name")
    public String name;

    @XmlElement(name = "opDate")
    @jakarta.xml.bind.annotation.adapters.XmlJavaTypeAdapter(InstantAdapter.class)
    public Instant operationDate;
}
