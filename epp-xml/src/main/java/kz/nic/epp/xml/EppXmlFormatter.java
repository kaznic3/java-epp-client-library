package kz.nic.epp.xml;

import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.StringWriter;
import java.util.Objects;

public final class EppXmlFormatter {
    public String prettyXml(EppMessage message) {
        Objects.requireNonNull(message, "message");
        try {
            TransformerFactory factory = XmlSecurity.newTransformerFactory();
            Transformer transformer = factory.newTransformer();
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no");
            transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
            StringWriter writer = new StringWriter();
            transformer.transform(new DOMSource(message.document()), new StreamResult(writer));
            return writer.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Unable to format XML", e);
        }
    }

    public String human(EppMessage message) {
        Objects.requireNonNull(message, "message");
        StringBuilder output = new StringBuilder();
        output.append("Тип: ").append(message.kind()).append(System.lineSeparator());
        if (message.greeting().isPresent()) {
            EppGreeting greeting = message.greeting().orElseThrow();
            line(output, "Сервер", greeting.serverId());
            line(output, "Дата сервера", greeting.serverDate());
            line(output, "Версии", String.join(", ", greeting.versions()));
            line(output, "Языки", String.join(", ", greeting.languages()));
            line(output, "Объекты", String.join(", ", greeting.objectUris()));
            line(output, "Расширения", String.join(", ", greeting.extensionUris()));
        }
        if (message.response().isPresent()) {
            EppResponse response = message.response().orElseThrow();
            line(output, "Статус", response.result().isSuccess() ? "Успех" : "Ошибка");
            line(output, "Код результата", Integer.toString(response.result().code()));
            line(output, "Сообщение", response.result().message());
            if (response.messageQueue() != null) {
                MessageQueue queue = response.messageQueue();
                String queueInfo = "count=" + queue.count()
                        + (queue.id() == null ? "" : ", id=" + queue.id());
                line(output, "Очередь", queueInfo);
                line(output, "Сообщение очереди", queue.message());
            }
            if (response.transactionId() != null) {
                line(output, "clTRID", response.transactionId().clientId());
                line(output, "svTRID", response.transactionId().serverId());
            }
            line(output, "resData элементов", Integer.toString(response.responseData().size()));
            line(output, "extension элементов", Integer.toString(response.extensions().size()));
        }
        return output.toString().stripTrailing();
    }

    private static void line(StringBuilder output, String name, String value) {
        if (value != null && !value.isBlank()) {
            output.append(name).append(": ").append(value).append(System.lineSeparator());
        }
    }
}
