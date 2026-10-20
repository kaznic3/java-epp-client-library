package kz.newt.eppclient.web;

import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.ColorScheme;
import com.vaadin.flow.component.page.Push;
import com.vaadin.flow.theme.aura.Aura;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Vaadin 25 applies no theme by default; Aura in dark mode keeps labels readable. */
@Push
@StyleSheet(Aura.STYLESHEET)
@ColorScheme(ColorScheme.Value.DARK)
@SpringBootApplication
public class EppClientWebApplication implements AppShellConfigurator {
    public static void main(String[] args) {
        SpringApplication.run(EppClientWebApplication.class, args);
    }
}
