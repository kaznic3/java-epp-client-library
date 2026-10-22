package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.icon.VaadinIcon;

/** A standard Vaadin button with the group's last result in its caption. */
final class NavItem extends Button {
    private final String name;

    NavItem(VaadinIcon icon, String name, String subtitle, Runnable action) {
        super(name, icon.create());
        this.name = name;
        setWidthFull();
        setTooltipText(subtitle);
        addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        addClickListener(event -> action.run());
    }

    void setActive(boolean active) {
        if (active) {
            removeThemeVariants(ButtonVariant.LUMO_TERTIARY);
            addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            getElement().setAttribute("aria-current", "page");
        } else {
            removeThemeVariants(ButtonVariant.LUMO_PRIMARY);
            addThemeVariants(ButtonVariant.LUMO_TERTIARY);
            getElement().removeAttribute("aria-current");
        }
    }

    /** Short right-aligned marker, e.g. the last EPP result code of this group. */
    void setMeta(String text) {
        setText(text.isBlank() ? name : name + " · " + text);
    }
}
