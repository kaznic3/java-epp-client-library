package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Host create addresses and host update changes; statuses stay in the shared status fields. */
final class HostForm extends FormLayout {
    private final TextField ipv4 = new TextField("IPv4 при создании (через запятую)");
    private final TextField ipv6 = new TextField("IPv6 при создании (через запятую)");
    private final TextField addIpv4 = new TextField("Добавить IPv4 (через запятую)");
    private final TextField addIpv6 = new TextField("Добавить IPv6 (через запятую)");
    private final TextField removeIpv4 = new TextField("Снять IPv4 (через запятую)");
    private final TextField removeIpv6 = new TextField("Снять IPv6 (через запятую)");
    private final TextField newName = new TextField("Новое имя хоста");

    HostForm(Runnable changed) {
        configureResponsive();
        for (TextField field : fields()) {
            Ui.requirement(field, false);
            field.setValueChangeMode(ValueChangeMode.EAGER);
            field.addValueChangeListener(event -> changed.run());
        }
        ipv4.setPlaceholder("192.0.2.1");
        ipv6.setPlaceholder("2001:db8::1");
        add(ipv4, ipv6, addIpv4, addIpv6, removeIpv4, removeIpv6);
        add(newName, 2);
        configure("");
    }

    /** Shared form-grid rules of Ui.responsive, applied from a method, not the constructor body. */
    private void configureResponsive() {
        Ui.responsive(this);
    }

    void configure(String command) {
        clearValues();
        boolean create = "host:create".equals(command);
        boolean update = "host:update".equals(command);
        setVisible(create || update);
        ipv4.setVisible(create);
        ipv6.setVisible(create);
        for (TextField field : updateFields()) field.setVisible(update);
    }

    /** Whether host:update changes anything besides statuses. */
    boolean hasChanges() {
        return updateFields().stream().anyMatch(field -> !field.isEmpty());
    }

    /** Field values in the keys EppConnectionService.prepare expects. */
    Map<String, String> values() {
        Map<String, String> values = new HashMap<>();
        values.put("hostIpv4", ipv4.getValue());
        values.put("hostIpv6", ipv6.getValue());
        values.put("hostAddIpv4", addIpv4.getValue());
        values.put("hostAddIpv6", addIpv6.getValue());
        values.put("hostRemoveIpv4", removeIpv4.getValue());
        values.put("hostRemoveIpv6", removeIpv6.getValue());
        values.put("hostNewName", newName.getValue());
        return values;
    }

    void clearValues() {
        fields().forEach(TextField::clear);
    }

    private List<TextField> updateFields() {
        return List.of(addIpv4, addIpv6, removeIpv4, removeIpv6, newName);
    }

    private List<TextField> fields() {
        return List.of(ipv4, ipv6, addIpv4, addIpv6, removeIpv4, removeIpv6, newName);
    }
}
