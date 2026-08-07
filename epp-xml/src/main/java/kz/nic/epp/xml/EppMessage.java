package kz.nic.epp.xml;

import org.w3c.dom.Document;

import java.util.Objects;
import java.util.Optional;

public final class EppMessage {
    private final String rawXml;
    private final Document document;
    private final EppMessageKind kind;
    private final EppGreeting greeting;
    private final EppResponse response;

    EppMessage(String rawXml, Document document, EppMessageKind kind,
               EppGreeting greeting, EppResponse response) {
        this.rawXml = Objects.requireNonNull(rawXml, "rawXml");
        this.document = Objects.requireNonNull(document, "document");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.greeting = greeting;
        this.response = response;
    }

    public String rawXml() {
        return rawXml;
    }

    public Document document() {
        return document;
    }

    public EppMessageKind kind() {
        return kind;
    }

    public Optional<EppGreeting> greeting() {
        return Optional.ofNullable(greeting);
    }

    public Optional<EppResponse> response() {
        return Optional.ofNullable(response);
    }

    public boolean isGreeting() {
        return kind == EppMessageKind.GREETING;
    }

    public boolean isResponse() {
        return kind == EppMessageKind.RESPONSE;
    }
}
