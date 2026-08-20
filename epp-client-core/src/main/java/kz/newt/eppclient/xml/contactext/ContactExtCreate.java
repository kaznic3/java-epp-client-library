package kz.newt.eppclient.xml.contactext;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;

/** {@code contact-ext:create}. */
@XmlRootElement(name = "create")
@XmlAccessorType(XmlAccessType.FIELD)
public class ContactExtCreate {
    @XmlElement(name = "residenceDetails", required = true)
    public ResidenceDetails residenceDetails;

    public static ContactExtCreate of(ResidenceDetails details) {
        ContactExtCreate result = new ContactExtCreate();
        result.residenceDetails = details;
        return result;
    }
}
