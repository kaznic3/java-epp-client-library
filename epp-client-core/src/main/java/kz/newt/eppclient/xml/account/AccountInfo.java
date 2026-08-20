package kz.newt.eppclient.xml.account;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;

/**
 * {@code account:info}: набор запрашиваемых полей передаётся пустыми элементами-маркерами. Поле
 * присутствует в запросе, если соответствующий маркер не null.
 */
@XmlRootElement(name = "info")
@XmlAccessorType(XmlAccessType.FIELD)
public class AccountInfo {
    @XmlElement(name = "balance")
    public Marker balance;

    @XmlElement(name = "creditLimit")
    public Marker creditLimit;

    @XmlElement(name = "lockedAmount")
    public Marker lockedAmount;

    @XmlElement(name = "lockedDomains")
    public Marker lockedDomains;

    /** Пустой элемент-маркер запрашиваемого поля. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class Marker {}

    public static Marker marker() {
        return new Marker();
    }
}
