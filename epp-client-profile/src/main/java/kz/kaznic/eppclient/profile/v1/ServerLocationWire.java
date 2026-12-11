package kz.kaznic.eppclient.profile.v1;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;

/** JAXB model of the registry srvloc-1.0 extension: create, update and infData share one type. */
public final class ServerLocationWire {
    /** Registry srvloc-1.0 namespace. */
    public static final String NAMESPACE = "urn:kaznic:params:xml:ns:srvloc-1.0";

    private ServerLocationWire() {}

    /** Address of the hosting server shared by all srvloc elements. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            name = "srvlocData",
            namespace = NAMESPACE,
            propOrder = {"street", "city", "sp"})
    public abstract static class Data {
        /** Creates an empty payload for JAXB field binding. */
        protected Data() {}

        /** Street address. */
        @XmlElement(namespace = NAMESPACE)
        public String street;

        /** City. */
        @XmlElement(namespace = NAMESPACE)
        public String city;

        /** State or province. */
        @XmlElement(namespace = NAMESPACE)
        public String sp;

        void set(ServerLocation location) {
            street = location.street();
            city = location.city();
            sp = location.province();
        }
    }

    /** srvloc:create extension of domain:create. */
    @XmlRootElement(name = "create", namespace = NAMESPACE)
    @XmlType(name = "srvlocCreate", namespace = NAMESPACE)
    public static final class Create extends Data {
        /** Creates an empty payload for JAXB field binding. */
        public Create() {}
    }

    /** srvloc:update extension of domain:update. */
    @XmlRootElement(name = "update", namespace = NAMESPACE)
    @XmlType(name = "srvlocUpdate", namespace = NAMESPACE)
    public static final class Update extends Data {
        /** Creates an empty payload for JAXB field binding. */
        public Update() {}
    }

    /** srvloc:infData returned with domain:info. */
    @XmlRootElement(name = "infData", namespace = NAMESPACE)
    @XmlType(name = "srvlocInfoData", namespace = NAMESPACE)
    public static final class InfoData extends Data {
        /** Creates an empty payload for JAXB field binding. */
        public InfoData() {}
    }
}
