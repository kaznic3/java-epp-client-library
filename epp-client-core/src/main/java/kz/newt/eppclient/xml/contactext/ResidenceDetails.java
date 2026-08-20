package kz.newt.eppclient.xml.contactext;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;

/** Блок residenceDetails: страна в атрибуте, тип и значение документа — вложенными элементами. */
@XmlAccessorType(XmlAccessType.FIELD)
public class ResidenceDetails {
    @XmlAttribute(name = "country", required = true)
    public String country;

    @XmlElement(name = "externalIdType", required = true)
    public String externalIdType;

    @XmlElement(name = "externalIdValue", required = true)
    public String externalIdValue;

    public static ResidenceDetails of(String country, String externalIdType, String value) {
        ResidenceDetails result = new ResidenceDetails();
        result.country = country;
        result.externalIdType = externalIdType;
        result.externalIdValue = value;
        return result;
    }

    /** externalIdValue содержит ИИН/БИН и не должен попадать в журналы. */
    @Override
    public String toString() {
        return "ResidenceDetails[country="
                + country
                + ", externalIdType="
                + externalIdType
                + ", externalIdValue=***]";
    }
}
