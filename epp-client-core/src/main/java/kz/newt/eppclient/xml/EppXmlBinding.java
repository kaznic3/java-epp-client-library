package kz.newt.eppclient.xml;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.Marshaller;
import jakarta.xml.bind.ValidationEvent;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import kz.newt.eppclient.EppClientException;

final class EppXmlBinding {
    private static final EppXmlBinding STANDARD = new EppXmlBinding();
    private final JAXBContext context;

    EppXmlBinding(Class<?>... extensionTypes) {
        List<Class<?>> types = new ArrayList<>();
        types.add(EppWire.Envelope.class);
        types.addAll(ContactWire.types());
        types.addAll(DomainWire.types());
        types.addAll(HostWire.types());
        types.addAll(SecDnsWire.types());
        types.addAll(RgpWire.types());
        types.addAll(List.of(extensionTypes));
        try {
            context = JAXBContext.newInstance(types.toArray(Class<?>[]::new));
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot initialize EPP JAXB binding", exception);
        }
    }

    static EppXmlBinding standard() {
        return STANDARD;
    }

    String marshal(Object value) throws EppClientException {
        try {
            var marshaller = context.createMarshaller();
            marshaller.setProperty(Marshaller.JAXB_FORMATTED_OUTPUT, false);
            marshaller.setProperty(Marshaller.JAXB_ENCODING, "UTF-8");
            StringWriter output = new StringWriter();
            marshaller.marshal(value, output);
            return output.toString();
        } catch (Exception exception) {
            throw new EppClientException("Cannot marshal EPP XML", exception);
        }
    }

    EppWire.Envelope unmarshal(String xml, Map<String, String> aliases) throws EppClientException {
        try {
            var document = SecureXml.parse(xml);
            var root = document.getDocumentElement();
            if (!EppWire.EPP.equals(root.getNamespaceURI()) || !"epp".equals(root.getLocalName()))
                throw new EppClientException("XML is not an EPP envelope");
            SecureXml.rewriteNamespaces(document, aliases);
            var unmarshaller = context.createUnmarshaller();
            // Keep unknown registry fields in diagnostic XML; reject failed value conversions.
            unmarshaller.setEventHandler(
                    event ->
                            event.getLinkedException() == null
                                    && event.getSeverity() != ValidationEvent.FATAL_ERROR);
            return unmarshaller.unmarshal(document, EppWire.Envelope.class).getValue();
        } catch (EppClientException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new EppClientException("Cannot parse EPP XML", exception);
        }
    }
}
