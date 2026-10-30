package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.TabSheet;
import com.vaadin.flow.component.tabs.TabSheetVariant;
import com.vaadin.flow.component.textfield.TextArea;
import java.util.HashMap;
import java.util.Map;

/**
 * One exchange of the journal in a window that can be moved and resized: the outcome, the request
 * and the response, each on its own tab. Long XML reads better here than in the narrow journal.
 */
final class ExchangeWindow extends Dialog {
    private final TabSheet tabs = new TabSheet();
    private final Map<Tab, String> texts = new HashMap<>();

    ExchangeWindow(
            String title,
            String summary,
            String request,
            String requestLabel,
            String response,
            String responseLabel) {
        setHeaderTitle(title);
        setDraggable(true);
        setResizable(true);
        setWidth("min(64rem, 92vw)");
        setHeight("min(48rem, 88vh)");
        Button close = new Button(VaadinIcon.CLOSE.create(), event -> close());
        close.addThemeVariants(ButtonVariant.TERTIARY);
        close.setAriaLabel("Закрыть окно");
        getHeader().add(close);

        tabs.setSizeFull();
        // A bordered sheet would be 2 px taller than the window body and add a second scrollbar.
        tabs.addThemeVariants(TabSheetVariant.AURA_NO_BORDER);
        page("Итог", summary);
        page(requestLabel.isBlank() ? "Запрос" : requestLabel, request);
        page(responseLabel.isBlank() ? "Ответ" : responseLabel, response);
        add(tabs);

        Button copy =
                new Button(
                        "Копировать вкладку",
                        VaadinIcon.COPY.create(),
                        event -> Ui.copy(texts.getOrDefault(tabs.getSelectedTab(), "")));
        copy.addThemeVariants(ButtonVariant.TERTIARY);
        Button done = new Button("Закрыть", event -> close());
        done.addThemeVariants(ButtonVariant.PRIMARY);
        getFooter().add(copy, done);
    }

    private void page(String label, String content) {
        if (content == null || content.isBlank()) return;
        texts.put(tabs.add(label, viewer(content)), content);
    }

    /** XML in the read-only code editor, other text (JSON, documents) in a plain text area. */
    private static Component viewer(String content) {
        if (content.stripLeading().startsWith("<")) {
            XmlCodeEditor editor = new XmlCodeEditor("");
            editor.setAccessibleName("XML");
            editor.setReadOnly(true);
            editor.setValue(XmlFormatting.forDisplay(content));
            editor.setSizeFull();
            return editor;
        }
        TextArea text = new TextArea();
        text.setReadOnly(true);
        text.setValue(content);
        text.setSizeFull();
        return text;
    }
}
