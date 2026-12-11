package kz.kaznic.eppclient.profile.v1;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.ArrayList;
import java.util.List;
import kz.kaznic.eppclient.xml.EppWire;

/**
 * JAXB model of the registry account-1.0. The request example of the document uses {@code
 * urn:ietf:params:xml:ns:account-1.0} while the greeting and the response use the registry's own
 * URI {@link #NAMESPACE}. Request and response namespaces remain distinct to match the registry
 * example.
 */
public final class AccountWire {
    /** Namespace of the account:info request, as in the registry example. */
    public static final String REQUEST_NAMESPACE = "urn:ietf:params:xml:ns:account-1.0";

    /** Namespace advertised in the greeting and used by responses. */
    public static final String NAMESPACE = "urn:kaznic:params:xml:ns:account-1.0";

    private AccountWire() {}

    /** account:info request; each non-null field asks for that item. */
    @XmlRootElement(name = "info", namespace = REQUEST_NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "accountInfo",
            namespace = REQUEST_NAMESPACE,
            propOrder = {"balance", "creditLimit", "lockedAmount", "lockedDomains"})
    public static final class InfoRequest {
        /** Creates an empty request for JAXB field binding. */
        public InfoRequest() {}

        /** Requests the balance when non-null. */
        @XmlElement(namespace = REQUEST_NAMESPACE)
        public EppWire.Empty balance;

        /** Requests the credit limit when non-null. */
        @XmlElement(namespace = REQUEST_NAMESPACE)
        public EppWire.Empty creditLimit;

        /** Requests the locked amount when non-null. */
        @XmlElement(namespace = REQUEST_NAMESPACE)
        public EppWire.Empty lockedAmount;

        /** Requests the list of domains holding locked funds when non-null. */
        @XmlElement(namespace = REQUEST_NAMESPACE)
        public EppWire.Empty lockedDomains;
    }

    /** account:infData response with amounts in their original text form. */
    @XmlRootElement(name = "infData", namespace = NAMESPACE)
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "accountInfoData",
            namespace = NAMESPACE,
            propOrder = {"balance", "creditLimit", "lockedAmount", "lockedDomains"})
    public static final class InfoData {
        /** Creates an empty response for JAXB field binding. */
        public InfoData() {}

        /** Account balance. */
        @XmlElement(namespace = NAMESPACE)
        public String balance;

        /** Credit limit. */
        @XmlElement(namespace = NAMESPACE)
        public String creditLimit;

        /** Amount locked by pending operations. */
        @XmlElement(namespace = NAMESPACE)
        public String lockedAmount;

        /** Domains for which funds are locked; null when not requested. */
        @XmlElement(namespace = NAMESPACE)
        public LockedDomains lockedDomains;
    }

    /** List of domains holding locked funds. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "accountLockedDomains", namespace = NAMESPACE)
    public static final class LockedDomains {
        /** Creates an empty list for JAXB field binding. */
        public LockedDomains() {}

        /** Mutable entries in XML order. */
        @XmlElement(name = "lockedDomain", namespace = NAMESPACE)
        public List<LockedDomain> values = new ArrayList<>();
    }

    /** One domain with the period and amount locked for it. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "accountLockedDomain",
            namespace = NAMESPACE,
            propOrder = {"domain", "period", "amount"})
    public static final class LockedDomain {
        /** Creates an empty entry for JAXB field binding. */
        public LockedDomain() {}

        /** Domain name. */
        @XmlElement(namespace = NAMESPACE)
        public String domain;

        /** Registration period the amount is locked for, in its original text form. */
        @XmlElement(namespace = NAMESPACE)
        public String period;

        /** Locked amount. */
        @XmlElement(namespace = NAMESPACE)
        public String amount;
    }
}
