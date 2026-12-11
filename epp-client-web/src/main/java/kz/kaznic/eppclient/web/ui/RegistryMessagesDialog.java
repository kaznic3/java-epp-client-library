package kz.kaznic.eppclient.web.ui;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextArea;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import kz.kaznic.eppclient.web.session.EppConnectionService;
import kz.kaznic.eppclient.web.session.ObjectHistory;
import kz.kaznic.eppclient.web.session.PollMessages;

/** Persisted registry messages, including their XML after they have been acknowledged. */
final class RegistryMessagesDialog extends Dialog {
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final int PAGE = 100;
    private final EppConnectionService connections;
    private final EppConnectionService.Status session;
    private final ObjectHistory.Scope scope;
    private final Grid<PollMessages.Message> grid = new Grid<>(PollMessages.Message.class, false);
    private final Checkbox pending = new Checkbox("Только без подтверждения");
    private final Span status = new Span();
    private final Button previous = new Button("Назад", e -> page(-1));
    private final Button next = new Button("Далее", e -> page(1));
    private final Button collect = new Button("Получить из реестра");
    private int offset;
    private Runnable unsubscribe = () -> {};

    RegistryMessagesDialog(EppConnectionService connections) {
        this.connections = connections;
        session = connections.status();
        scope = connections.historyScope(session);
        setHeaderTitle("Сообщения реестра");
        setWidth("min(72rem, 96vw)");
        setHeight("min(46rem, 90vh)");
        setResizable(true);
        grid.addColumn(m -> date(m.receivedAt()))
                .setHeader("Получено")
                .setWidth("11rem")
                .setFlexGrow(0);
        grid.addColumn(PollMessages.Message::kind).setHeader("Тип");
        grid.addColumn(PollMessages.Message::object).setHeader("Объект");
        grid.addColumn(m -> m.acknowledged() ? "Подтверждено" : "Без подтверждения")
                .setHeader("ack");
        grid.addColumn(PollMessages.Message::messageId).setHeader("msgID");
        grid.asSingleSelect()
                .addValueChangeListener(
                        e -> {
                            if (e.getValue() != null) show(e.getValue());
                        });
        grid.setSizeFull();
        grid.setEmptyStateText("Сохранённых сообщений нет");
        pending.addValueChangeListener(
                e -> {
                    offset = 0;
                    refresh();
                });
        collect.setTooltipText("Сохранить сообщения локально и подтвердить их получение в реестре");
        collect.addClickListener(
                e -> {
                    collect.setEnabled(false);
                    UI ui = UI.getCurrent();
                    connections
                            .pollNow(session)
                            .whenComplete(
                                    (count, error) ->
                                            ui.access(
                                                    () -> {
                                                        if (!isOpened()) return;
                                                        refresh();
                                                        if (error != null)
                                                            status.setText(
                                                                    "Не удалось получить сообщения: "
                                                                            + Workbench.message(
                                                                                    Workbench
                                                                                            .unwrap(
                                                                                                    error)));
                                                    }));
                });
        Button refresh = new Button("Обновить", e -> refresh());
        HorizontalLayout controls = new HorizontalLayout(collect, refresh, pending);
        controls.setWrap(true);
        VerticalLayout content =
                new VerticalLayout(
                        new Span(scope.host() + ":" + scope.port() + " · " + scope.login()),
                        new Span(
                                "Сообщения сохраняются до ack. Выберите строку, чтобы прочитать сообщение и XML."),
                        controls,
                        status,
                        grid,
                        new HorizontalLayout(previous, next));
        content.setSizeFull();
        content.setPadding(false);
        content.expand(grid);
        add(content);
        getFooter().add(new Button("Закрыть", e -> close()));
        addOpenedChangeListener(
                e -> {
                    unsubscribe.run();
                    if (e.isOpened()) {
                        UI ui = UI.getCurrent();
                        unsubscribe =
                                connections.subscribe(
                                        update ->
                                                ui.access(
                                                        () -> {
                                                            if (isOpened()) refresh();
                                                        }));
                        refresh();
                    } else unsubscribe = () -> {};
                });
        addDetachListener(e -> unsubscribe.run());
    }

    private void page(int delta) {
        offset = Math.max(0, offset + delta * PAGE);
        refresh();
    }

    private void refresh() {
        collect.setEnabled(connections.status() == session && session.connected());
        try {
            int count = connections.pollMessages().count(scope, pending.getValue());
            if (offset >= count) offset = count == 0 ? 0 : ((count - 1) / PAGE) * PAGE;
            grid.setItems(connections.pollMessages().list(scope, pending.getValue(), offset, PAGE));
            previous.setEnabled(offset > 0);
            next.setEnabled(offset + PAGE < count);
            String note =
                    connections.indicators().session() == session
                            ? connections.indicators().pollNote()
                            : "";
            status.setText("Сообщений: " + count + (note.isEmpty() ? "" : ". " + note));
        } catch (Exception failure) {
            status.setText(
                    "Не удалось прочитать сообщения: "
                            + Workbench.message(failure)
                            + ". Нажмите «Обновить».");
        }
    }

    private static void show(PollMessages.Message message) {
        Dialog detail = new Dialog();
        detail.setHeaderTitle("Сообщение " + message.messageId());
        detail.setWidth("min(60rem, 94vw)");
        TextArea text = new TextArea("Сообщение");
        text.setValue(message.summary());
        text.setReadOnly(true);
        text.setWidthFull();
        TextArea xml = new TextArea("XML ответа");
        xml.setValue(message.responseXml());
        xml.setReadOnly(true);
        xml.setWidthFull();
        xml.setHeight("20rem");
        detail.add(
                new Span(
                        "В очереди: "
                                + date(message.queuedAt())
                                + " · ack: "
                                + date(message.ackedAt())),
                text,
                xml);
        detail.getFooter().add(new Button("Закрыть", e -> detail.close()));
        detail.open();
    }

    private static String date(Instant value) {
        return value == null ? "—" : DATE.format(value);
    }
}
