package kz.kaznic.eppclient.xml;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAnyElement;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.ArrayList;
import java.util.List;

/**
 * Handwritten JAXB model of the RFC 5730 envelope shared by all object mappings. Fields are public
 * so that JAXB binds them directly and profile codecs can fill commands and read responses; null
 * fields are omitted from outgoing XML.
 */
public final class EppWire {
    /** RFC 5730 base namespace. */
    public static final String EPP = "urn:ietf:params:xml:ns:epp-1.0";

    private EppWire() {}

    /** Root {@code <epp>} element; exactly one of its children is set in a valid document. */
    @XmlRootElement(name = "epp", namespace = EPP)
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Envelope {
        /** Creates an empty envelope for JAXB field binding. */
        public Envelope() {}

        /** Client hello request; a non-null value sends {@code <hello/>}. */
        @XmlElement(namespace = EPP)
        public Empty hello;

        /** Server greeting received after connecting or after a hello. */
        @XmlElement(namespace = EPP)
        public Greeting greeting;

        /** Client command; null for greetings and responses. */
        @XmlElement(namespace = EPP)
        public Command command;

        /** Server response to a command; null for outgoing documents. */
        @XmlElement(namespace = EPP)
        public Response response;
    }

    /**
     * RFC 5730 {@code <command>}. Exactly one operation field is set, optionally followed by an
     * extension block and the client transaction identifier.
     */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(
            propOrder = {
                "check",
                "info",
                "create",
                "delete",
                "update",
                "renew",
                "transfer",
                "poll",
                "login",
                "logout",
                "hello",
                "extension",
                "clTRID"
            })
    public static final class Command {
        /** Creates an empty command for JAXB field binding. */
        public Command() {}

        /** Object payload of a check operation. */
        @XmlElement(namespace = EPP)
        public ObjectContainer check;

        /** Object payload of an info operation. */
        @XmlElement(namespace = EPP)
        public ObjectContainer info;

        /** Object payload of a create operation. */
        @XmlElement(namespace = EPP)
        public ObjectContainer create;

        /** Object payload of a delete operation. */
        @XmlElement(namespace = EPP)
        public ObjectContainer delete;

        /** Object payload of an update operation. */
        @XmlElement(namespace = EPP)
        public ObjectContainer update;

        /** Object payload of a renew operation. */
        @XmlElement(namespace = EPP)
        public ObjectContainer renew;

        /** Object payload of a transfer operation; the op attribute selects the action. */
        @XmlElement(namespace = EPP)
        public ObjectContainer transfer;

        /** Poll request or acknowledgement. */
        @XmlElement(namespace = EPP)
        public PollRequest poll;

        /** Login with credentials; sensitive values must not enter logs. */
        @XmlElement(namespace = EPP)
        public Login login;

        /** Logout request; a non-null value sends {@code <logout/>}. */
        @XmlElement(namespace = EPP)
        public Empty logout;

        /** Hello carried inside a command element; normally unused. */
        @XmlElement(namespace = EPP)
        public Empty hello;

        /** Command extensions such as secDNS, RGP or registry-specific data. */
        @XmlElement(namespace = EPP)
        public Extension extension;

        /** Client transaction identifier echoed by the server in its response. */
        @XmlElement(namespace = EPP)
        public String clTRID;
    }

    /** Element without content, used for {@code <hello/>} and {@code <logout/>}. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Empty {
        /** Creates the empty element. */
        public Empty() {}
    }

    /** Operation element wrapping one object-specific payload. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class ObjectContainer {
        /** Creates an empty container for JAXB field binding. */
        public ObjectContainer() {}

        /** Transfer action attribute (request, query, approve, reject, cancel); null otherwise. */
        @XmlAttribute public String op;

        /** Object payload bound to a known JAXB type or retained as a DOM element. */
        @XmlAnyElement(lax = true)
        public Object value;
    }

    /** Container whose children are bound by type: {@code <extension>} or {@code <resData>}. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Extension {
        /** Creates an empty container for JAXB field binding. */
        public Extension() {}

        /** Mutable child values in XML order; unknown elements remain DOM elements. */
        @XmlAnyElement(lax = true)
        public List<Object> values = new ArrayList<>();
    }

    /** RFC 5730 {@code <response>} with results, queue state and optional data. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Response {
        /** Creates an empty response for JAXB field binding. */
        public Response() {}

        /** Mutable result entries in XML order; a valid response has at least one. */
        @XmlElement(namespace = EPP)
        public List<Result> result = new ArrayList<>();

        /** Message queue state; null when the server reports none. */
        @XmlElement(namespace = EPP)
        public MessageQueue msgQ;

        /** Object-specific response data; null when the command returns none. */
        @XmlElement(namespace = EPP)
        public Extension resData;

        /** Response extensions; null when absent. */
        @XmlElement(namespace = EPP)
        public Extension extension;

        /** Unmodeled children such as trID, retained as JAXB values or DOM elements. */
        @XmlAnyElement(lax = true)
        public List<Object> unknown = new ArrayList<>();
    }

    /** One RFC 5730 {@code <result>} with its code and human-readable message. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Result {
        /** Creates an empty result for JAXB field binding. */
        public Result() {}

        /** Four-digit EPP result code. */
        @XmlAttribute public int code;

        /** Server message text. */
        @XmlElement(namespace = EPP)
        public String msg;

        /** Unmodeled children such as value and extValue, retained for error details. */
        @XmlAnyElement(lax = true)
        public List<Object> unknown = new ArrayList<>();
    }

    /** RFC 5730 {@code <poll>} request or acknowledgement. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class PollRequest {
        /** Creates an empty poll element for JAXB field binding. */
        public PollRequest() {}

        /** Poll operation: req or ack. */
        @XmlAttribute public String op;

        /** Identifier of the message to acknowledge; null for req. */
        @XmlAttribute(name = "msgID")
        public String messageId;
    }

    /** RFC 5730 {@code <msgQ>} describing the head of the registrar's message queue. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class MessageQueue {
        /** Creates an empty queue element for JAXB field binding. */
        public MessageQueue() {}

        /** Number of queued messages; null when the attribute is missing. */
        @XmlAttribute public Integer count;

        /** Identifier of the message at the head of the queue. */
        @XmlAttribute public String id;

        /** Enqueue timestamp in its original XML form. */
        @XmlElement(namespace = EPP)
        public String qDate;

        /** Human-readable message text. */
        @XmlElement(namespace = EPP)
        public String msg;
    }

    /** RFC 5730 {@code <login>}; contains credentials and must not be logged unredacted. */
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = {"clID", "pw", "newPW", "options", "svcs"})
    public static final class Login {
        /** Creates an empty login for JAXB field binding. */
        public Login() {}

        /** Client identifier of the registrar. */
        @XmlElement(namespace = EPP)
        public String clID;

        /** Current password; sensitive data. */
        @XmlElement(namespace = EPP)
        public String pw;

        /** Replacement password, or null to keep the current one; sensitive data. */
        @XmlElement(namespace = EPP)
        public String newPW;

        /** Protocol version and response language. */
        @XmlElement(namespace = EPP)
        public Options options;

        /** Object and extension namespaces requested for the session. */
        @XmlElement(namespace = EPP)
        public Services svcs;
    }

    /** Login options: protocol version and response language. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Options {
        /** Creates empty options for JAXB field binding. */
        public Options() {}

        /** EPP protocol version, normally 1.0. */
        @XmlElement(namespace = EPP)
        public String version;

        /** Response language tag advertised by the server, such as en. */
        @XmlElement(namespace = EPP)
        public String lang;
    }

    /** Namespaces the client asks to use during the session. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Services {
        /** Creates an empty service list for JAXB field binding. */
        public Services() {}

        /** Mutable object namespace URIs in XML order. */
        @XmlElement(name = "objURI", namespace = EPP)
        public List<String> objectUris = new ArrayList<>();

        /** Extension namespace URIs; null omits the svcExtension element. */
        @XmlElement(name = "svcExtension", namespace = EPP)
        public ServiceExtension extension;
    }

    /** {@code <svcExtension>} list of extension namespace URIs. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class ServiceExtension {
        /** Creates an empty extension list for JAXB field binding. */
        public ServiceExtension() {}

        /** Mutable extension namespace URIs in XML order. */
        @XmlElement(name = "extURI", namespace = EPP)
        public List<String> extensionUris = new ArrayList<>();
    }

    /** RFC 5730 {@code <greeting>} with the server identity and service menu. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Greeting {
        /** Creates an empty greeting for JAXB field binding. */
        public Greeting() {}

        /** Server identifier. */
        @XmlElement(namespace = EPP)
        public String svID;

        /** Versions, languages and namespaces the server supports. */
        @XmlElement(namespace = EPP)
        public ServiceMenu svcMenu;
    }

    /** Greeting {@code <svcMenu>}: everything the server offers before login. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class ServiceMenu {
        /** Creates an empty menu for JAXB field binding. */
        public ServiceMenu() {}

        /** Mutable supported protocol versions. */
        @XmlElement(name = "version", namespace = EPP)
        public List<String> versions = new ArrayList<>();

        /** Mutable supported response languages. */
        @XmlElement(name = "lang", namespace = EPP)
        public List<String> languages = new ArrayList<>();

        /** Mutable supported object namespace URIs. */
        @XmlElement(name = "objURI", namespace = EPP)
        public List<String> objectUris = new ArrayList<>();

        /** Supported extension namespace URIs; null when the server advertises none. */
        @XmlElement(name = "svcExtension", namespace = EPP)
        public ServiceExtension extension;
    }
}
