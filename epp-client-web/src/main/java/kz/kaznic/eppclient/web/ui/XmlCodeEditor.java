package kz.kaznic.eppclient.web.ui;

import com.vaadin.flow.component.AbstractSinglePropertyField;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.dependency.NpmPackage;

/** A locally bundled XML editor; every edit is synchronized before a send-button event. */
@Tag("epp-xml-editor")
@JsModule("./xml-code-editor.js")
@NpmPackage(value = "codemirror", version = "6.0.2")
@NpmPackage(value = "@codemirror/lang-xml", version = "6.1.0")
@NpmPackage(value = "@codemirror/language", version = "6.13.1")
@NpmPackage(value = "@codemirror/state", version = "6.7.6")
@NpmPackage(value = "@codemirror/view", version = "6.43.15")
@NpmPackage(value = "@codemirror/commands", version = "6.11.1")
@NpmPackage(value = "@lezer/highlight", version = "1.2.5")
final class XmlCodeEditor extends AbstractSinglePropertyField<XmlCodeEditor, String>
        implements HasSize {
    XmlCodeEditor(String label) {
        super("value", "", false);
        getElement().setProperty("label", label);
        setWidthFull();
        setMinHeight("6rem");
    }

    void setMaxLength(int length) {
        getElement().setProperty("maxLength", length);
    }

    /** Name for screen readers when a heading next to the editor replaces its visible label. */
    void setAccessibleName(String name) {
        getElement().setProperty("accessibleName", name);
    }

    void onFormat(Runnable action) {
        getElement().addEventListener("format-xml", event -> action.run());
    }
}
