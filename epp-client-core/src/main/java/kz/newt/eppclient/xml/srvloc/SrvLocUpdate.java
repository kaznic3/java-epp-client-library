package kz.newt.eppclient.xml.srvloc;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;

/** {@code srvloc:update}: улица, город и регион размещения серверов. */
@XmlRootElement(name = "update")
@XmlAccessorType(XmlAccessType.FIELD)
public class SrvLocUpdate {
    @XmlElement(name = "street", required = true)
    public String street;

    @XmlElement(name = "city", required = true)
    public String city;

    @XmlElement(name = "sp", required = true)
    public String province;

    public static SrvLocUpdate of(String street, String city, String province) {
        SrvLocUpdate result = new SrvLocUpdate();
        result.street = street;
        result.city = city;
        result.province = province;
        return result;
    }
}
