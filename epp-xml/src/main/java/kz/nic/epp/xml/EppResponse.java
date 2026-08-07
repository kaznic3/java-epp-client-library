package kz.nic.epp.xml;

import org.w3c.dom.Element;

import java.util.List;

public record EppResponse(
        EppResult result,
        MessageQueue messageQueue,
        List<Element> responseData,
        List<Element> extensions,
        TransactionId transactionId) {
    public EppResponse {
        responseData = List.copyOf(responseData);
        extensions = List.copyOf(extensions);
    }
}
