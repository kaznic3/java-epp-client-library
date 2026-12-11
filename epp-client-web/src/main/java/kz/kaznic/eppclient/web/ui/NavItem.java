package kz.kaznic.eppclient.web.ui;

import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.badge.BadgeVariant;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.sidenav.SideNavItem;

/** A command group in the side navigation; its badge shows the group's last result. */
final class NavItem extends SideNavItem {
    private final Badge result = new Badge();

    NavItem(String group, VaadinIcon icon, String description) {
        super(CommandCatalog.title(group), MainView.class, group);
        setPrefixComponent(icon.create());
        setTooltipText(description);
        result.addThemeVariants(BadgeVariant.SMALL);
        result.setVisible(false);
        setSuffixComponent(result);
    }

    /** Last EPP result code of the group, "✓" after a greeting or "ошибка"; blank hides it. */
    void setMeta(String text) {
        result.setText(text);
        result.setVisible(!text.isBlank());
        result.removeThemeVariants(BadgeVariant.SUCCESS, BadgeVariant.ERROR);
        if (text.matches("1\\d{3}") || "✓".equals(text))
            result.addThemeVariants(BadgeVariant.SUCCESS);
        else if (text.matches("2\\d{3}") || "ошибка".equals(text))
            result.addThemeVariants(BadgeVariant.ERROR);
    }
}
