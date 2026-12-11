package kz.kaznic.eppclient.web.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasLabel;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.H5;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.orderedlayout.ScrollerVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.splitlayout.SplitLayout;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.function.SerializableFunction;

/**
 * Shared layout and field conventions, using Vaadin components and the application's Aura palette.
 */
final class Ui {
    private Ui() {}

    /** Required inputs share a marker; optional inputs keep a short, uncluttered label. */
    static void requirement(Component field, boolean required) {
        if (field instanceof HasLabel labeled) {
            labeled.setLabel(
                    labeled.getLabel()
                            .replaceFirst(" \\((optional|необязательно)\\)$", "")
                            .strip());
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

    /** Vertical scroll area with narrow scrollbars and overflow edge indicators. */
    static Scroller scroller(Component content) {
        Scroller scroller = new Scroller(content, Scroller.ScrollDirection.VERTICAL);
        scroller.addThemeVariants(ScrollerVariant.OVERFLOW_INDICATORS);
        scroller.getStyle().set("scrollbar-width", "thin");
        return scroller;
    }

    /**
     * Configures a narrow splitter with a drag handle. The Aura SMALL variant is excluded because
     * {@code theme="small"} also reduces the size of components inside the layout.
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

    /** Applies the column rules of {@link #form()} to a custom form layout. */
    static <T extends FormLayout> T responsive(T form) {
        form.addClassName("epp-form-grid");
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
        title.addClassName("epp-form-section");
        return title;
    }

    /** The same authInfo input affordance is used for contacts and domains. */
    static Button authInfo(PasswordField field) {
        Button generate = new Button(VaadinIcon.MAGIC.create());
        generate.addThemeVariants(ButtonVariant.TERTIARY);
        generate.setTooltipText("Сгенерировать authInfo");
        generate.setAriaLabel("Сгенерировать authInfo");
        generate.addClickListener(
                event -> {
                    field.setValue(AuthInfoGenerator.generate());
                    FormExamples.generateSecret(field);
                });
        field.setPlaceholder("Генерируется автоматически при создании");
        // Generated when empty, so styles.css does not outline it as a missing required input.
        field.addClassName("epp-generated");
        field.setSuffixComponent(generate);
        return generate;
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

    /**
     * Moves the initial focus of an open confirmation to «Отмена», so a repeated Enter (or Ctrl+
     * Enter on the form) does not confirm a destructive action. The web component focuses the
     * confirm button on {@code vaadin-overlay-open}; this listener runs after it.
     */
    static void focusCancel(ConfirmDialog dialog) {
        dialog.getElement()
                .executeJs(
                        "const dialog = this;"
                                + "dialog.shadowRoot?.addEventListener('vaadin-overlay-open', () =>"
                                + " dialog.querySelector('[slot=\"cancel-button\"]')?.focus());");
    }

    static String shorten(String value) {
        return value.length() > 40 ? value.substring(0, 39) + "…" : value;
    }
}
