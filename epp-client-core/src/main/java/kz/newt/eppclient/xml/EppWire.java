package kz.newt.eppclient.xml;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAnyElement;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.ArrayList;
import java.util.List;

public final class EppWire {
    public static final String EPP = "urn:ietf:params:xml:ns:epp-1.0";

    private EppWire() {}

    @XmlRootElement(name = "epp", namespace = EPP)
    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Envelope {
        @XmlElement(namespace = EPP)
        public Empty hello;

        @XmlElement(namespace = EPP)
        public Greeting greeting;

        @XmlElement(namespace = EPP)
        public Command command;

        @XmlElement(namespace = EPP)
        public Response response;
    }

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
        @XmlElement(namespace = EPP)
        public ObjectContainer check;

        @XmlElement(namespace = EPP)
        public ObjectContainer info;

        @XmlElement(namespace = EPP)
        public ObjectContainer create;

        @XmlElement(namespace = EPP)
        public ObjectContainer delete;

        @XmlElement(namespace = EPP)
        public ObjectContainer update;

        @XmlElement(namespace = EPP)
        public ObjectContainer renew;

        @XmlElement(namespace = EPP)
        public ObjectContainer transfer;

        @XmlElement(namespace = EPP)
        public PollRequest poll;

        @XmlElement(namespace = EPP)
        public Login login;

        @XmlElement(namespace = EPP)
        public Empty logout;

        @XmlElement(namespace = EPP)
        public Empty hello;

        @XmlElement(namespace = EPP)
        public Extension extension;

        @XmlElement(namespace = EPP)
        public String clTRID;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Empty {}

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class ObjectContainer {
        @XmlAttribute public String op;

        @XmlAnyElement(lax = true)
        public Object value;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Extension {
        @XmlAnyElement(lax = true)
        public List<Object> values = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Response {
        @XmlElement(namespace = EPP)
        public List<Result> result = new ArrayList<>();

        @XmlElement(namespace = EPP)
        public MessageQueue msgQ;

        @XmlElement(namespace = EPP)
        public Extension resData;

        @XmlElement(namespace = EPP)
        public Extension extension;

        @XmlAnyElement(lax = true)
        public List<Object> unknown = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Result {
        @XmlAttribute public int code;

        @XmlElement(namespace = EPP)
        public String msg;

        @XmlAnyElement(lax = true)
        public List<Object> unknown = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class PollRequest {
        @XmlAttribute public String op;

        @XmlAttribute(name = "msgID")
        public String messageId;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class MessageQueue {
        @XmlAttribute public Integer count;
        @XmlAttribute public String id;

        @XmlElement(namespace = EPP)
        public String qDate;

        @XmlElement(namespace = EPP)
        public String msg;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = {"clID", "pw", "newPW", "options", "svcs"})
    public static final class Login {
        @XmlElement(namespace = EPP)
        public String clID;

        @XmlElement(namespace = EPP)
        public String pw;

        @XmlElement(namespace = EPP)
        public String newPW;

        @XmlElement(namespace = EPP)
        public Options options;

        @XmlElement(namespace = EPP)
        public Services svcs;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Options {
        @XmlElement(namespace = EPP)
        public String version;

        @XmlElement(namespace = EPP)
        public String lang;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Services {
        @XmlElement(name = "objURI", namespace = EPP)
        public List<String> objectUris = new ArrayList<>();

        @XmlElement(name = "svcExtension", namespace = EPP)
        public ServiceExtension extension;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class ServiceExtension {
        @XmlElement(name = "extURI", namespace = EPP)
        public List<String> extensionUris = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class Greeting {
        @XmlElement(namespace = EPP)
        public String svID;

        @XmlElement(namespace = EPP)
        public ServiceMenu svcMenu;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static final class ServiceMenu {
        @XmlElement(name = "version", namespace = EPP)
        public List<String> versions = new ArrayList<>();

        @XmlElement(name = "lang", namespace = EPP)
        public List<String> languages = new ArrayList<>();

        @XmlElement(name = "objURI", namespace = EPP)
        public List<String> objectUris = new ArrayList<>();

        @XmlElement(name = "svcExtension", namespace = EPP)
        public ServiceExtension extension;
    }
}
