package kz.newt.eppclient.kaznic.v2026;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.xml.EppWire;

/**
 * JAXB model of KazNIC account-1.0. The request example of the document uses {@code
 * urn:ietf:params:xml:ns:account-1.0} while the greeting and the response use the {@code
 * urn:kaznic} URI; the codec sends the URI the server advertises and accepts every alias.
 */
public final class AccountWire {
    public static final String NAMESPACE = "urn:kaznic:params:xml:ns:account-1.0";

    private AccountWire() {}

    @XmlRootElement(name = "info", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "accountInfo",
            namespace = NAMESPACE,
            propOrder = {"balance", "creditLimit", "lockedAmount", "lockedDomains"})
    public static final class InfoRequest {
        @XmlElement(namespace = NAMESPACE)
        public EppWire.Empty balance;

        @XmlElement(namespace = NAMESPACE)
        public EppWire.Empty creditLimit;

        @XmlElement(namespace = NAMESPACE)
        public EppWire.Empty lockedAmount;

        @XmlElement(namespace = NAMESPACE)
        public EppWire.Empty lockedDomains;
    }

    @XmlRootElement(name = "infData", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "accountInfoData",
            namespace = NAMESPACE,
            propOrder = {"balance", "creditLimit", "lockedAmount", "lockedDomains"})
    public static final class InfoData {
        @XmlElement(namespace = NAMESPACE)
        public String balance;

        @XmlElement(namespace = NAMESPACE)
        public String creditLimit;

        @XmlElement(namespace = NAMESPACE)
        public String lockedAmount;

        @XmlElement(namespace = NAMESPACE)
        public LockedDomains lockedDomains;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "accountLockedDomains", namespace = NAMESPACE)
    public static final class LockedDomains {
        @XmlElement(name = "lockedDomain", namespace = NAMESPACE)
        public List<LockedDomain> values = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "accountLockedDomain",
            namespace = NAMESPACE,
            propOrder = {"domain", "period", "amount"})
    public static final class LockedDomain {
        @XmlElement(namespace = NAMESPACE)
        public String domain;

        @XmlElement(namespace = NAMESPACE)
        public String period;

        @XmlElement(namespace = NAMESPACE)
        public String amount;
    }
}
