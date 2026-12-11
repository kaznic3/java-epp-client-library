package kz.kaznic.eppclient.web.ui;

import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;

/**
 * Command-specific information line at the top of a form; hidden when no description is defined.
 */
final class FormHint extends HorizontalLayout {
    private final Span text = new Span();

    FormHint() {
        Icon icon = VaadinIcon.INFO_CIRCLE.create();
        icon.setColor("var(--vaadin-text-color-secondary)");
        icon.setSize("var(--aura-font-size-m)");
        icon.getStyle().set("flex", "none").set("margin-top", "0.15em");
        setWidthFull();
        setPadding(false);
        setSpacing(false);
        addClassName("epp-form-hint");
        setAlignItems(Alignment.START);
        add(icon, text);
        setVisible(false);
    }

    void setText(String value) {
        text.setText(value);
        setVisible(!value.isBlank());
    }
}
