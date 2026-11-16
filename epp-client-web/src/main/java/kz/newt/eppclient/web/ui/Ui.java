package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasLabel;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.H5;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.orderedlayout.ScrollerVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.splitlayout.SplitLayout;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.function.SerializableFunction;

/**
 * Shared layout and field conventions, using Vaadin components and the application's Aura palette.
 */
final class Ui {
    private Ui() {}

    /** Labels optional inputs consistently and exposes required inputs to assistive technology. */
    static void requirement(Component field, boolean required) {
        if (field instanceof HasLabel labeled) {
            String label = labeled.getLabel().replaceFirst(" \\(optional\\)$", "");
            labeled.setLabel(label + (required ? "" : " (optional)"));
        }
        if (field instanceof HasValue<?, ?> value) value.setRequiredIndicatorVisible(required);
        field.getElement().setAttribute("data-required", String.valueOf(required));
    }

    /** Muted small text for hints, captions and the second line of list items. */
    static <T extends HasStyle> T secondary(T component) {
        component
                .getStyle()
                .set("color", "var(--vaadin-text-color-secondary)")
                .set("font-size", "var(--aura-font-size-s)");
        return component;
    }

    /** Switches a status line between Aura's error color and the muted color. */
    static <T extends HasStyle> T alert(T component, boolean alert) {
        component
                .getStyle()
                .set(
                        "color",
                        alert ? "var(--aura-red-text)" : "var(--vaadin-text-color-secondary)");
        return component;
    }

    /** Vertical scroll area with thin scrollbars and hairlines while content continues. */
    static Scroller scroller(Component content) {
        Scroller scroller = new Scroller(content, Scroller.ScrollDirection.VERTICAL);
        scroller.addThemeVariants(ScrollerVariant.OVERFLOW_INDICATORS);
        scroller.getStyle().set("scrollbar-width", "thin");
        return scroller;
    }

    /**
     * A hairline splitter with a small grip instead of the default 8 px bar. The SMALL variant is
     * not used: in Aura {@code theme="small"} also shrinks every component inside the layout.
     */
    static SplitLayout hairline(SplitLayout split) {
        split.getStyle()
                .set("--vaadin-split-layout-splitter-size", "1px")
                .set("--vaadin-split-layout-splitter-target-size", "9px")
                .set(
                        "--vaadin-split-layout-splitter-background",
                        "var(--vaadin-border-color-secondary)")
                .set("--vaadin-split-layout-handle-background", "var(--vaadin-border-color)");
        return split;
    }

    /** Fields flow into two columns and fall back to one when the panel is narrow. */
    static FormLayout form() {
        return responsive(new FormLayout());
    }

    /** The column rules of {@link #form()} for a form class of its own. */
    static <T extends FormLayout> T responsive(T form) {
        form.setAutoResponsive(true);
        form.setAutoRows(true);
        form.setColumnWidth("14rem");
        form.setMaxColumns(2);
        form.setExpandColumns(true);
        form.setExpandFields(true);
        form.setWidthFull();
        return form;
    }

    /** A section title that starts a new row of the form. */
    static H5 section(String text) {
        H5 title = new H5(text);
        title.getStyle().set("margin-top", "var(--vaadin-gap-s)");
        return title;
    }

    /** List item with a main line and a muted explanation; the closed field shows the main line. */
    static <T> ComponentRenderer<Component, T> twoLines(
            SerializableFunction<T, String> main, SerializableFunction<T, String> detail) {
        return new ComponentRenderer<>(
                item -> {
                    VerticalLayout lines =
                            new VerticalLayout(
                                    new Span(main.apply(item)),
                                    secondary(new Span(detail.apply(item))));
                    lines.setPadding(false);
                    lines.setSpacing(false);
                    return lines;
                });
    }

    /** Writes to the clipboard on the client and confirms with a short notification. */
    static void copy(String value) {
        UI.getCurrent().getPage().executeJs("navigator.clipboard.writeText($0)", value);
        Notification notification =
                Notification.show(
                        "Скопировано: " + shorten(value), 2000, Notification.Position.BOTTOM_END);
        notification.addThemeVariants(NotificationVariant.SUCCESS);
    }

    static String shorten(String value) {
        return value.length() > 40 ? value.substring(0, 39) + "…" : value;
    }
}
