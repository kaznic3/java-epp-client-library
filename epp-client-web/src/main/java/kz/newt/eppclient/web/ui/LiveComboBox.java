package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.combobox.ComboBox;
import java.util.Collection;
import java.util.Objects;

/** Free text with session suggestions; input reaches the XML preview before blur or Enter. */
final class LiveComboBox extends ComboBox<String> {
    private String draft;
    private Runnable onInput = () -> {};

    LiveComboBox(String label) {
        super(label);
        setItems(java.util.List.of());
        setAllowCustomValue(true);
        // A ComboBox commits a custom value only on blur. Keep its live input separately so
        // suggestions and the cursor stay intact while the server prepares a preview.
        getElement()
                .addEventListener(
                        "input",
                        event ->
                                acceptInput(
                                        event.getEventData()
                                                .get("element.inputElement.value")
                                                .asText()))
                .addEventData("element.inputElement.value");
        addValueChangeListener(event -> draft = null);
    }

    void onInput(Runnable listener) {
        onInput = listener;
    }

    private void acceptInput(String text) {
        String previous = inputText();
        draft = text == null ? "" : text;
        if (!previous.equals(draft)) onInput.run();
    }

    String inputText() {
        return draft != null ? draft : Objects.requireNonNullElse(getValue(), "");
    }

    boolean inputEmpty() {
        return inputText().isBlank();
    }

    /** Refreshing known handles must neither commit nor discard an in-progress edit. */
    void suggestions(Collection<String> items) {
        String previous = getValue();
        String input = draft;
        setItems(items);
        if (!Objects.equals(previous, getValue())) setValue(previous);
        draft = input;
    }

    @Override
    public void setValue(String value) {
        draft = null;
        super.setValue(value);
    }

    @Override
    public void clear() {
        draft = null;
        super.clear();
    }
}
