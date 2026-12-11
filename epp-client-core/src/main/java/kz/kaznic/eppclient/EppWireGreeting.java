package kz.kaznic.eppclient;

import java.util.Objects;
import kz.kaznic.eppclient.profile.EppGreeting;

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

    /**
     * Returns the exact hello request XML.
     *
     * @return hello XML as sent
     */
    public String requestXml() {
        return requestXml;
    }

    /**
     * Returns the exact greeting XML received from the server.
     *
     * @return greeting XML as received
     */
    public String responseXml() {
        return responseXml;
    }

    /**
     * Returns the capabilities parsed from the greeting.
     *
     * @return parsed greeting
     */
    public EppGreeting greeting() {
        return greeting;
    }

    /**
     * Describes the hello exchange for diagnostics without the XML documents.
     *
     * @return text with masked XML markers
     */
    @Override
    public String toString() {
        return "EppWireGreeting[requestXml=<sensitive>, responseXml=<sensitive>]";
    }
}
