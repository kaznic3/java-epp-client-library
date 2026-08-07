package kz.nic.epp.template;

import kz.nic.epp.xml.XmlSecurity;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

import javax.xml.transform.OutputKeys;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class XmlTemplateRenderer {
    private static final Pattern VARIABLE = Pattern.compile("\\$\\{([A-Za-z][A-Za-z0-9_.-]*)}");

    public String render(String template, Map<String, ?> variables) throws TemplateException {
        Objects.requireNonNull(template, "template");
        Objects.requireNonNull(variables, "variables");
        try {
            Document document = parse(template);
            substitute(document.getDocumentElement(), variables);
            return serialize(document);
        } catch (TemplateException e) {
            throw e;
        } catch (Exception e) {
            throw new TemplateException("Unable to render XML template", e);
        }
    }

    public String render(Path template, Map<String, ?> variables) throws TemplateException {
        try {
            return render(Files.readString(template, StandardCharsets.UTF_8), variables);
        } catch (TemplateException e) {
            throw e;
        } catch (Exception e) {
            throw new TemplateException("Unable to read XML template: " + template, e);
        }
    }

    private static Document parse(String template) throws Exception {
        return XmlSecurity.newDocumentBuilder().parse(new InputSource(new StringReader(template)));
    }

    private static void substitute(Node node, Map<String, ?> variables) throws TemplateException {
        if (node.getNodeType() == Node.TEXT_NODE || node.getNodeType() == Node.CDATA_SECTION_NODE) {
            node.setNodeValue(replace(node.getNodeValue(), variables));
        }
        if (node.getNodeType() == Node.ELEMENT_NODE) {
            NamedNodeMap attributes = node.getAttributes();
            for (int i = 0; i < attributes.getLength(); i++) {
                Node attribute = attributes.item(i);
                attribute.setNodeValue(replace(attribute.getNodeValue(), variables));
            }
        }
        for (Node child = node.getFirstChild(); child != null; child = child.getNextSibling()) {
            substitute(child, variables);
        }
    }

    private static String replace(String value, Map<String, ?> variables) throws TemplateException {
        Matcher matcher = VARIABLE.matcher(value);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String name = matcher.group(1);
            if (!variables.containsKey(name) || variables.get(name) == null) {
                throw new TemplateException("Missing template variable: " + name);
            }
            matcher.appendReplacement(result, Matcher.quoteReplacement(String.valueOf(variables.get(name))));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private static String serialize(Document document) throws Exception {
        var transformer = XmlSecurity.newTransformerFactory().newTransformer();
        transformer.setOutputProperty(OutputKeys.ENCODING, StandardCharsets.UTF_8.name());
        transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no");
        StringWriter output = new StringWriter();
        transformer.transform(new DOMSource(document), new StreamResult(output));
        return output.toString();
    }
}
