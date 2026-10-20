package kz.newt.eppclient.web;

import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.ColorScheme;
import com.vaadin.flow.component.page.Push;
import com.vaadin.flow.theme.aura.Aura;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Vaadin 25 applies no theme by default; Aura in dark mode keeps labels readable, and styles.css
 * retunes it into the messenger-like look of the workbench.
 */
@Push
@StyleSheet(Aura.STYLESHEET)
@StyleSheet("styles.css")
@ColorScheme(ColorScheme.Value.DARK)
@SpringBootApplication
public class EppClientWebApplication implements AppShellConfigurator {
    public static void main(String[] args) {
        SpringApplication.run(EppClientWebApplication.class, args);
    }
}
