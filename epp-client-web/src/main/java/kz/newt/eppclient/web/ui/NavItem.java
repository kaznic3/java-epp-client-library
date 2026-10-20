package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;

/** One row of the left navigation, drawn like a chat list entry. */
final class NavItem extends Div {
    private final Span meta = new Span();

    NavItem(String key, VaadinIcon icon, String name, String subtitle, Runnable action) {
        addClassName("tg-nav-item");
        getElement().setAttribute("role", "button");
        getElement().setAttribute("tabindex", "0");
        getElement().setAttribute("title", name);
        Div avatar = new Div(icon.create());
        avatar.addClassNames("tg-avatar", "c-" + key);
        Span title = new Span(name);
        title.addClassName("tg-nav-name");
        meta.addClassName("tg-nav-meta");
        Div row = new Div(title, meta);
        row.addClassName("tg-nav-row");
        Span sub = new Span(subtitle);
        sub.addClassName("tg-nav-sub");
        Div text = new Div(row, sub);
        text.addClassName("tg-nav-text");
        add(avatar, text);
        addClickListener(event -> action.run());
        getElement()
                .addEventListener("keydown", event -> action.run())
                .setFilter("event.key === 'Enter' || event.key === ' '")
                .preventDefault();
    }

    void setActive(boolean active) {
        setClassName("active", active);
    }

    /** Short right-aligned marker, e.g. the last EPP result code of this group. */
    void setMeta(String text) {
        meta.setText(text);
    }
}
