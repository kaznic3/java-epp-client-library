package kz.newt.eppclient;

import java.util.Objects;
import kz.newt.eppclient.profile.EppGreeting;

/** Exact hello request and server greeting XML, plus parsed server capabilities. */
public final class EppWireGreeting {
    private final String requestXml;
    private final String responseXml;
    private final EppGreeting greeting;

    EppWireGreeting(String requestXml, String responseXml, EppGreeting greeting) {
        this.requestXml = Objects.requireNonNull(requestXml, "requestXml");
        this.responseXml = Objects.requireNonNull(responseXml, "responseXml");
        this.greeting = Objects.requireNonNull(greeting, "greeting");
    }

    public String requestXml() {
        return requestXml;
    }

    public String responseXml() {
        return responseXml;
    }

    public EppGreeting greeting() {
        return greeting;
    }

    @Override
    public String toString() {
        return "EppWireGreeting[requestXml=<sensitive>, responseXml=<sensitive>]";
    }
}
