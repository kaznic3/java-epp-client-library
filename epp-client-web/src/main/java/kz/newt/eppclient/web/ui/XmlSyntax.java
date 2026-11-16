package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.html.Div;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kz.newt.eppclient.xml.SecureXml;

/**
 * Pretty-prints XML and colors tags, attribute names and values. Every token is escaped before it
 * reaches the page, so server data is never injected as markup; non-XML content (RDAP JSON, plain
 * text) falls back to escaped plain text.
 */
final class XmlSyntax {
    private static final Pattern TAG = Pattern.compile("<[^<>]*>");
    private static final Pattern ATTRIBUTE = Pattern.compile("([\\w.:-]+)(=)(\"[^\"]*\"|'[^']*')");

    private static final String TAG_COLOR = "#0b7285";
    private static final String NAME_COLOR = "#7048a8";
    private static final String VALUE_COLOR = "#0a7d33";

    private XmlSyntax() {}

    /** Highlighted block with a light background, suitable for details inside a journal entry. */
    static Component block(String content, String ariaLabel) {
        Div box = new Div(view(content, ariaLabel));
        box.setWidthFull();
        box.getStyle()
                .set("background", "var(--lumo-contrast-5pct)")
                .set("padding", "0.5rem 0.75rem")
                .set("border-radius", "var(--lumo-border-radius-m)")
                .set("font-size", "var(--lumo-font-size-xs)");
        return box;
    }

    static Component view(String content, String ariaLabel) {
        StringBuilder html =
                new StringBuilder(
                        "<pre style=\"margin:0;white-space:pre-wrap;overflow-wrap:anywhere;\"");
        if (ariaLabel != null && !ariaLabel.isBlank())
            html.append(" aria-label=\"").append(escape(ariaLabel)).append('"');
        html.append('>');
        for (String line : format(content).split("\n", -1))
            html.append(highlight(line)).append('\n');
        html.append("</pre>");
        return new Html(html.toString());
    }

    /** Whole documents go through the hardened parser; mixed text keeps its labels per block. */
    static String format(String content) {
        if (content == null || content.isBlank()) return content == null ? "" : content;
        try {
            return SecureXml.serialize(SecureXml.parse(content));
        } catch (RuntimeException whole) {
            StringBuilder output = new StringBuilder();
            for (String block : content.split("\n\n")) {
                String label = "";
                String body = block;
                int start = block.indexOf('<');
                if (start > 0) {
                    label = block.substring(0, start);
                    body = block.substring(start);
                }
                if (body.strip().startsWith("<")) {
                    try {
                        body = SecureXml.serialize(SecureXml.parse(body));
                    } catch (RuntimeException ignored) {
                        // Not parseable XML; shown as colored plain text below.
                    }
                }
                if (output.length() > 0) output.append("\n\n");
                output.append(label).append(body);
            }
            return output.toString();
        }
    }

    private static String highlight(String line) {
        StringBuilder html = new StringBuilder();
        Matcher tags = TAG.matcher(line);
        int cursor = 0;
        while (tags.find()) {
            if (tags.start() > cursor) html.append(escape(line.substring(cursor, tags.start())));
            html.append(highlightTag(tags.group()));
            cursor = tags.end();
        }
        if (cursor < line.length()) html.append(escape(line.substring(cursor)));
        return html.toString();
    }

    private static String highlightTag(String tag) {
        StringBuilder html = new StringBuilder();
        Matcher attributes = ATTRIBUTE.matcher(tag);
        int cursor = 0;
        while (attributes.find()) {
            if (attributes.start() > cursor)
                html.append(span(TAG_COLOR, escape(tag.substring(cursor, attributes.start()))));
            html.append(span(NAME_COLOR, escape(attributes.group(1))));
            html.append(span(TAG_COLOR, "="));
            html.append(span(VALUE_COLOR, escape(attributes.group(3))));
            cursor = attributes.end();
        }
        if (cursor < tag.length()) html.append(span(TAG_COLOR, escape(tag.substring(cursor))));
        return html.toString();
    }

    private static String span(String color, String escapedText) {
        return "<span style=\"color:" + color + "\">" + escapedText + "</span>";
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
