package kz.kaznic.eppclient.web.ui;

import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Host create addresses and host update changes; statuses stay in the shared status fields. */
final class HostForm extends FormLayout {
    private final TextField ipv4 = new TextField("IPv4-адреса");
    private final TextField ipv6 = new TextField("IPv6-адреса");
    private final TextField addIpv4 = new TextField("Добавить IPv4");
    private final TextField addIpv6 = new TextField("Добавить IPv6");
    private final TextField removeIpv4 = new TextField("Снять IPv4");
    private final TextField removeIpv6 = new TextField("Снять IPv6");
    private final TextField newName = new TextField("Новое имя хоста");

    HostForm(Runnable changed) {
        configureResponsive();
        for (TextField field : fields()) {
            Ui.requirement(field, false);
            field.setValueChangeMode(ValueChangeMode.EAGER);
            field.addValueChangeListener(event -> changed.run());
        }
        FormExamples.hint(ipv4, FormExamples.IPV4);
        FormExamples.hint(ipv6, FormExamples.IPV6);
        FormExamples.hint(addIpv4, FormExamples.SECOND_IPV4);
        FormExamples.hint(addIpv6, FormExamples.SECOND_IPV6);
        removeIpv4.setPlaceholder(FormExamples.IPV4);
        removeIpv6.setPlaceholder(FormExamples.IPV6);
        newName.setPlaceholder(FormExamples.SECOND_HOST);
        add(Ui.section("IP-адреса"), 2);
        add(ipv4, ipv6, addIpv4, addIpv6, removeIpv4, removeIpv6);
        add(newName, 2);
        ipv4.setHelperText("Несколько адресов — через запятую");
        ipv6.setHelperText("Несколько адресов — через запятую");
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
        return updateFields().stream().anyMatch(field -> !FormExamples.empty(field));
    }

    /** Field values in the keys EppConnectionService.prepare expects. */
    Map<String, String> values() {
        Map<String, String> values = new HashMap<>();
        values.put("hostIpv4", FormExamples.value(ipv4));
        values.put("hostIpv6", FormExamples.value(ipv6));
        values.put("hostAddIpv4", FormExamples.value(addIpv4));
        values.put("hostAddIpv6", FormExamples.value(addIpv6));
        values.put("hostRemoveIpv4", FormExamples.value(removeIpv4));
        values.put("hostRemoveIpv6", FormExamples.value(removeIpv6));
        values.put("hostNewName", FormExamples.value(newName));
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
