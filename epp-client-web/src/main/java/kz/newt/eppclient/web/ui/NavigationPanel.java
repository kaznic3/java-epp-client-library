package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Left panel: object groups like a chat list, with logout and exit pinned at the bottom. */
final class NavigationPanel extends Div {
    private final Map<String, NavItem> groups = new LinkedHashMap<>();
    private final Consumer<String> onGroup;

    NavigationPanel(Consumer<String> onGroup, Runnable onLogout, Runnable onExit) {
        this.onGroup = onGroup;
        addClassNames("tg-panel", "tg-nav");
        Span caption = new Span("Объекты и команды");
        caption.addClassName("tg-nav-caption");
        add(caption);
        group("contact", VaadinIcon.USER_CARD, "Контакты: check, info, create…");
        group("domain", VaadinIcon.GLOBE, "Домены: check, info, renew…");
        group("host", VaadinIcon.SERVER, "Хосты и glue-адреса");
        group("poll", VaadinIcon.ENVELOPES, "Очередь сообщений: req, ack");
        group("account", VaadinIcon.WALLET, "Баланс регистратора");
        group("tools", VaadinIcon.TOOLS, "translit, sign-doc, rdap");
        group("session", VaadinIcon.KEY, "hello, смена пароля");
        Div spacer = new Div();
        spacer.addClassName("tg-nav-spacer");
        add(
                spacer,
                new NavItem(
                        "logout",
                        VaadinIcon.SIGN_OUT,
                        "logout",
                        "Выйти из EPP, сменить аккаунт",
                        onLogout),
                new NavItem("exit", VaadinIcon.POWER_OFF, "exit", "Закрыть приложение", onExit));
    }

    private void group(String key, VaadinIcon icon, String subtitle) {
        NavItem item = new NavItem(key, icon, key, subtitle, () -> onGroup.accept(key));
        groups.put(key, item);
        add(item);
    }

    void select(String group) {
        groups.forEach((key, item) -> item.setActive(key.equals(group)));
    }

    /** Shows the last result of a group next to its name, like a chat's last message time. */
    void mark(String group, String value) {
        NavItem item = groups.get(group);
        if (item != null) item.setMeta(value);
    }

    void clearMarks() {
        groups.values().forEach(item -> item.setMeta(""));
    }
}
