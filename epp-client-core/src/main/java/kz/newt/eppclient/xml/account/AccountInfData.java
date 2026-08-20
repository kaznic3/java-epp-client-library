package kz.newt.eppclient.xml.account;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** {@code account:infData}: ответ на запрос состояния счёта регистратора. */
@XmlRootElement(name = "infData")
@XmlAccessorType(XmlAccessType.FIELD)
public class AccountInfData {
    @XmlElement(name = "balance")
    public BigDecimal balance;

    @XmlElement(name = "creditLimit")
    public BigDecimal creditLimit;

    @XmlElement(name = "lockedAmount")
    public BigDecimal lockedAmount;

    @XmlElement(name = "lockedDomains")
    public LockedDomains lockedDomains;

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class LockedDomains {
        @XmlElement(name = "lockedDomain")
        public List<LockedDomain> lockedDomains = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class LockedDomain {
        @XmlElement(name = "domain")
        public String domain;

        @XmlElement(name = "period")
        public Integer period;

        @XmlElement(name = "amount")
        public BigDecimal amount;
    }
}
