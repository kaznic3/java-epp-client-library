package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Object groups and session actions in the left panel. */
final class NavigationPanel extends VerticalLayout {
    static final java.util.Set<String> GROUPS =
            java.util.Set.of("domain", "contact", "host", "poll", "account", "tools", "session");

    private final Map<String, NavItem> groups = new LinkedHashMap<>();
    private final Consumer<String> onGroup;

    NavigationPanel(Consumer<String> onGroup, Runnable onLogout, Runnable onExit) {
        this.onGroup = onGroup;
        setSizeFull();
        setMinWidth("12rem");
        add(new H3("Команды"));
        VerticalLayout items = new VerticalLayout();
        items.setPadding(false);
        Scroller scroller = new Scroller(items);
        scroller.setSizeFull();
        add(scroller);
        expand(scroller);
        group("contact", VaadinIcon.USER_CARD, "Контакты: check, info, create…");
        group("domain", VaadinIcon.GLOBE, "Домены: check, info, renew…");
        group("host", VaadinIcon.SERVER, "Хосты и glue-адреса");
        group("poll", VaadinIcon.ENVELOPES, "Очередь сообщений: req, ack");
        group("account", VaadinIcon.WALLET, "Баланс регистратора");
        group("tools", VaadinIcon.TOOLS, "translit, sign-doc, rdap");
        group("session", VaadinIcon.KEY, "hello, смена пароля");
        groups.values().forEach(items::add);
        add(
                new NavItem(
                        VaadinIcon.SIGN_OUT, "logout", "Выйти из EPP, сменить аккаунт", onLogout),
                new NavItem(VaadinIcon.POWER_OFF, "exit", "Закрыть приложение", onExit));
    }

    private void group(String key, VaadinIcon icon, String subtitle) {
        NavItem item = new NavItem(icon, key, subtitle, () -> onGroup.accept(key));
        groups.put(key, item);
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
