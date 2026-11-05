package kz.newt.eppclient;

import java.io.IOException;
import java.util.Objects;

/** A server response arrived but could not be decoded. XML is available for the local UI only. */
public final class EppWireDecodeException extends IOException {
    /** Unredacted request XML; serialized only together with the exception. */
    private final String requestXml;

    /** Unredacted response XML; serialized only together with the exception. */
    private final String responseXml;

    EppWireDecodeException(String requestXml, String responseXml, Throwable cause) {
        super("Cannot decode EPP response", cause);
        this.requestXml = Objects.requireNonNull(requestXml, "requestXml");
        this.responseXml = Objects.requireNonNull(responseXml, "responseXml");
    }

    /**
     * Exact, unredacted request XML. Keep it in memory and out of logs.
     *
     * @return request XML that produced the undecodable response
     */
    public String requestXml() {
        return requestXml;
    }

    /**
     * Exact, unredacted server response XML. Keep it in memory and out of logs.
     *
     * @return response XML that could not be decoded
     */
    public String responseXml() {
        return responseXml;
    }
}
