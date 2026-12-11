package kz.kaznic.eppclient.web.ui;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import javax.xml.XMLConstants;
import kz.kaznic.eppclient.xml.SecureXml;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** Indents structural XML without rewriting text, attributes, entities or CDATA. */
final class XmlFormatting {
    private static final String INDENT = "    ";

    private static final class Chunk {
        final int start;
        int end;
        Element element;
        int openingEnd;
        int closingStart;
        final List<Chunk> children = new ArrayList<>();

        Chunk(int start, int end) {
            this.start = start;
            this.end = end;
        }
    }

    private XmlFormatting() {}

    static String format(String xml) {
        if (xml.isBlank()) return xml;
        var document = SecureXml.parse(xml);
        var elements = document.getElementsByTagName("*");
        int elementIndex = 0;
        List<Chunk> roots = new ArrayList<>();
        Deque<Chunk> parents = new ArrayDeque<>();
        int position = 0;
        while (position < xml.length()) {
            int start = position;
            position = tokenEnd(xml, start);
            if (xml.startsWith("</", start)) {
                Chunk parent = parents.pop();
                parent.closingStart = start;
                parent.end = position;
                continue;
            }
            Chunk chunk = new Chunk(start, position);
            (parents.isEmpty() ? roots : parents.peek().children).add(chunk);
            if (xml.charAt(start) == '<'
                    && !xml.startsWith("<!", start)
                    && !xml.startsWith("<?", start)) {
                chunk.element = (Element) elements.item(elementIndex++);
                chunk.openingEnd = position;
                if (xml.charAt(position - 2) != '/') parents.push(chunk);
            }
        }
        StringBuilder formatted = new StringBuilder(xml.length());
        for (Chunk root : roots) {
            if (whitespace(xml, root)) continue;
            if (!formatted.isEmpty()) formatted.append('\n');
            append(formatted, xml, root, 0, false);
        }
        return formatted.toString();
    }

    /** The document is already validated; scan quoted attributes without regex backtracking. */
    private static int tokenEnd(String xml, int start) {
        if (xml.charAt(start) != '<') {
            int next = xml.indexOf('<', start);
            return next < 0 ? xml.length() : next;
        }
        if (xml.startsWith("<!--", start)) return xml.indexOf("-->", start + 4) + 3;
        if (xml.startsWith("<![CDATA[", start)) return xml.indexOf("]]>", start + 9) + 3;
        if (xml.startsWith("<?", start)) return xml.indexOf("?>", start + 2) + 2;
        char quote = 0;
        for (int index = start + 1; index < xml.length(); index++) {
            char current = xml.charAt(index);
            if (quote != 0) {
                if (current == quote) quote = 0;
            } else if (current == '\'' || current == '"') {
                quote = current;
            } else if (current == '>') {
                return index + 1;
            }
        }
        throw new IllegalArgumentException("Незавершённый XML-тег");
    }

    /** Invalid/truncated responses and non-XML tool output must remain readable as received. */
    static String forDisplay(String value) {
        if (value == null || value.isBlank() || !value.stripLeading().startsWith("<")) return value;
        try {
            return format(value);
        } catch (IllegalArgumentException exception) {
            return value;
        }
    }

    private static void append(
            StringBuilder output, String xml, Chunk chunk, int depth, boolean preserveSpace) {
        if (chunk.element == null || chunk.closingStart == 0 || depth >= 128) {
            output.append(xml, chunk.start, chunk.end);
            return;
        }
        String space = chunk.element.getAttributeNS(XMLConstants.XML_NS_URI, "space");
        boolean preserve = "preserve".equals(space) || (preserveSpace && !"default".equals(space));
        if (preserve || !structural(chunk.element)) {
            output.append(xml, chunk.start, chunk.end);
            return;
        }
        output.append(xml, chunk.start, chunk.openingEnd);
        for (Chunk child : chunk.children) {
            if (whitespace(xml, child)) continue;
            output.append('\n').append(INDENT.repeat(depth + 1));
            append(output, xml, child, depth + 1, preserve);
        }
        output.append('\n').append(INDENT.repeat(depth));
        output.append(xml, chunk.closingStart, chunk.end);
    }

    private static boolean structural(Element element) {
        boolean markup = false;
        for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
            switch (child.getNodeType()) {
                case Node.ELEMENT_NODE -> markup = true;
                case Node.COMMENT_NODE, Node.PROCESSING_INSTRUCTION_NODE -> {}
                case Node.TEXT_NODE -> {
                    if (!xmlWhitespace(child.getNodeValue())) return false;
                }
                default -> {
                    return false;
                }
            }
        }
        return markup;
    }

    private static boolean whitespace(String xml, Chunk chunk) {
        return chunk.element == null && xmlWhitespace(xml.substring(chunk.start, chunk.end));
    }

    private static boolean xmlWhitespace(String value) {
        return value.chars().allMatch(c -> c == ' ' || c == '\t' || c == '\r' || c == '\n');
    }
}
