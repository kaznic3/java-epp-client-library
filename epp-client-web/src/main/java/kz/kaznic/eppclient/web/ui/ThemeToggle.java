package kz.kaznic.eppclient.web.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.dependency.JsModule;

/** Browser-local light/dark preference, shared by the login screen, workbench and dialogs. */
@Tag("epp-theme-toggle")
@JsModule("./theme-toggle.js")
final class ThemeToggle extends Component {}
