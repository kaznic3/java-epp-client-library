package kz.newt.eppclient.xml.contactext;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;

/** {@code contact-ext:update}. */
@XmlRootElement(name = "update")
@XmlAccessorType(XmlAccessType.FIELD)
public class ContactExtUpdate {
    @XmlElement(name = "residenceDetails", required = true)
    public ResidenceDetails residenceDetails;

    public static ContactExtUpdate of(ResidenceDetails details) {
        ContactExtUpdate result = new ContactExtUpdate();
        result.residenceDetails = details;
        return result;
    }
}
