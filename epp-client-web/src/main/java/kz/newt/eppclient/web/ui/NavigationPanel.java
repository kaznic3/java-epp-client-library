package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.sidenav.SideNav;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Command groups as links of the side navigation. The address selects the group, e.g. {@code
 * /contact}, so the browser's back and forward buttons move between groups.
 */
final class NavigationPanel extends SideNav {
    static final Set<String> GROUPS =
            Set.of("domain", "contact", "host", "poll", "account", "tools", "session");

    static final String DEFAULT_GROUP = "domain";

    private final Map<String, NavItem> groups = new LinkedHashMap<>();

    NavigationPanel() {
        setLabel("Команды");
        setWidthFull();
        group("contact", VaadinIcon.USER_CARD, "Контакты: check, info, create…");
        group("domain", VaadinIcon.GLOBE, "Домены: check, info, renew…");
        group("host", VaadinIcon.SERVER, "Хосты и glue-адреса");
        group("poll", VaadinIcon.ENVELOPES, "Очередь сообщений: req, ack");
        group("account", VaadinIcon.WALLET, "Баланс регистратора");
        group("tools", VaadinIcon.TOOLS, "translit, sign-doc, rdap");
        group("session", VaadinIcon.KEY, "hello, смена пароля");
        // The start address shows the default group, so its link is current there as well.
        groups.get(DEFAULT_GROUP).setPathAliases(Set.of(""));
    }

    private void group(String key, VaadinIcon icon, String description) {
        NavItem item = new NavItem(key, icon, description);
        groups.put(key, item);
        addItem(item);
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
