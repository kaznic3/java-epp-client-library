package kz.newt.eppclient.xml.srvloc;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;

/** {@code srvloc:infData}: улица, город и регион размещения серверов. */
@XmlRootElement(name = "infData")
@XmlAccessorType(XmlAccessType.FIELD)
public class SrvLocInfData {
    @XmlElement(name = "street", required = true)
    public String street;

    @XmlElement(name = "city", required = true)
    public String city;

    @XmlElement(name = "sp", required = true)
    public String province;
}
