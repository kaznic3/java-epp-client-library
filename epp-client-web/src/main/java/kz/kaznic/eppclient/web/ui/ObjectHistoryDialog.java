package kz.kaznic.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridSortOrder;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.AttachmentType;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.provider.CallbackDataProvider;
import com.vaadin.flow.data.provider.DataProvider;
import com.vaadin.flow.data.provider.Query;
import com.vaadin.flow.data.provider.SortDirection;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.server.streams.DownloadEvent;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Stream;
import kz.kaznic.eppclient.web.session.ObjectHistory;

/** A searchable event log backed by paged SQL queries. */
final class ObjectHistoryDialog extends Dialog {
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter CSV_DATE =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final int EXPORT_PAGE = 500;
    private final TextField search = new TextField("ID / имя");
    private final Select<String> type = new Select<>();
    private final Grid<ObjectHistory.Entry> grid = new Grid<>(ObjectHistory.Entry.class, false);
    private final Span status = new Span();
    private final Button retry = new Button("Повторить", event -> retry());
    private final ObjectHistory history;
    private final ObjectHistory.Scope scope;
    private CallbackDataProvider<ObjectHistory.Entry, Void> data;
    private boolean readError;

    /** Sort order of the last grid query; the CSV export follows it. */
    private volatile List<ObjectHistory.Order> orders = List.of();

    ObjectHistoryDialog(ObjectHistory history, ObjectHistory.Scope scope) {
        this.history = history;
        this.scope = scope;
        setHeaderTitle("История операций");
        setWidth("min(72rem, 96vw)");
        setHeight("min(46rem, 90vh)");
        setResizable(true);
        search.setPlaceholder("Найти объект");
        search.setClearButtonVisible(true);
        search.setValueChangeMode(ValueChangeMode.LAZY);
        search.addValueChangeListener(event -> filter());
        type.setLabel("Тип объекта");
        type.setItems("Все", "Контакт", "Домен", "Хост");
        type.setValue("Все");
        Ui.requirement(search, false);
        Ui.requirement(type, false);
        type.addValueChangeListener(event -> filter());
        HorizontalLayout filters = new HorizontalLayout(search, type);
        filters.setWidthFull();
        filters.setWrap(true);
        filters.expand(search);
        grid.addColumn(e -> e.type().label())
                .setHeader("Тип")
                .setAutoWidth(true)
                .setFlexGrow(0)
                .setSortProperty(ObjectHistory.SortField.TYPE.name());
        grid.addColumn(ObjectHistory.Entry::identifier)
                .setHeader("ID / имя")
                .setAutoWidth(true)
                .setSortProperty(ObjectHistory.SortField.IDENTIFIER.name());
        grid.addColumn(e -> e.action().label())
                .setHeader("Действие")
                .setAutoWidth(true)
                .setSortProperty(ObjectHistory.SortField.ACTION.name());
        var dateColumn =
                grid.addColumn(e -> date(e.occurredAt()))
                        .setHeader("Дата")
                        .setAutoWidth(true)
                        .setSortProperty(ObjectHistory.SortField.DATE.name());
        grid.sort(List.of(new GridSortOrder<>(dateColumn, SortDirection.DESCENDING)));
        grid.setPageSize(50);
        grid.setSizeFull();
        grid.setEmptyStateText("Событий не найдено");
        Span context =
                Ui.secondary(
                        new Span(
                                scope.host()
                                        + ":"
                                        + scope.port()
                                        + " · "
                                        + scope.profile()
                                        + " · "
                                        + scope.login()));
        retry.addThemeVariants(ButtonVariant.TERTIARY);
        retry.setVisible(false);
        HorizontalLayout statusRow = new HorizontalLayout(status, retry);
        statusRow.setAlignItems(FlexComponent.Alignment.BASELINE);
        statusRow.setWrap(true);
        VerticalLayout content = new VerticalLayout(context, filters, statusRow, grid);
        content.setSizeFull();
        content.setPadding(false);
        content.expand(grid);
        add(content);
        Button csv = new Button("Экспорт CSV", VaadinIcon.DOWNLOAD.create());
        csv.addThemeVariants(ButtonVariant.TERTIARY);
        csv.setTooltipText("Выгрузить события с текущим фильтром и сортировкой");
        Anchor export =
                new Anchor(DownloadHandler.fromInputStream(this::csv), AttachmentType.DOWNLOAD, "");
        export.add(csv);
        getFooter().add(export, new Button("Закрыть", event -> close()));
        connect();
    }

    /** All events matching the filter, in the grid's order, as CSV for Excel (UTF-8, «;»). */
    private DownloadResponse csv(DownloadEvent event) {
        ObjectHistory.Filter[] filter = new ObjectHistory.Filter[1];
        // The handler may run outside the session lock; the filter fields are UI state.
        event.getUI().accessSynchronously(() -> filter[0] = currentFilter());
        List<ObjectHistory.Order> sort = orders;
        StringBuilder text = new StringBuilder("﻿Тип;ID / имя;Действие;Дата\r\n");
        try {
            for (int offset = 0; ; offset += EXPORT_PAGE) {
                List<ObjectHistory.Entry> page =
                        history.list(scope, filter[0], sort, offset, EXPORT_PAGE);
                for (ObjectHistory.Entry entry : page)
                    text.append(cell(entry.type().label()))
                            .append(';')
                            .append(cell(entry.identifier()))
                            .append(';')
                            .append(cell(entry.action().label()))
                            .append(';')
                            .append(
                                    cell(
                                            entry.occurredAt() == null
                                                    ? ""
                                                    : CSV_DATE.format(entry.occurredAt())))
                            .append("\r\n");
                if (page.size() < EXPORT_PAGE) break;
            }
        } catch (IOException | RuntimeException exception) {
            return DownloadResponse.error(
                    500, "Не удалось прочитать историю: " + reason(exception));
        }
        byte[] bytes = text.toString().getBytes(StandardCharsets.UTF_8);
        String login = scope.login().replaceAll("[^A-Za-z0-9._-]", "_");
        String host = scope.host().replaceAll("[^A-Za-z0-9._-]", "_");
        return new DownloadResponse(
                new ByteArrayInputStream(bytes),
                "history-" + login + "-" + host + ".csv",
                "text/csv; charset=utf-8",
                bytes.length);
    }

    /**
     * A CSV value for a spreadsheet. A value starting with {@code =}, {@code +}, {@code -},
     * {@code @}, a tab or a carriage return gets a leading apostrophe, so it is shown as text
     * instead of being evaluated as a formula. A value with a separator, a quote or a line break is
     * quoted.
     */
    static String cell(String value) {
        String text = value == null ? "" : value;
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) text = "'" + text;
        return text.matches("(?s).*[;\"\\r\\n].*") ? '"' + text.replace("\"", "\"\"") + '"' : text;
    }

    /** Opens the database and attaches the paged data provider; a failure is shown with retry. */
    private void connect() {
        try {
            history.initialize();
            data = DataProvider.fromCallbacks(this::fetch, this::count);
            grid.setDataProvider(data);
        } catch (IOException | RuntimeException exception) {
            failed(exception);
        }
    }

    /** Clears a read failure and queries the database again with the current filter. */
    private void retry() {
        readError = false;
        search.setEnabled(true);
        type.setEnabled(true);
        retry.setVisible(false);
        status.setText("");
        status.getElement().removeAttribute("role");
        status.getStyle().remove("color");
        if (data == null) connect();
        else filter();
    }

    private void filter() {
        if (data != null && !readError) {
            data.refreshAll();
            grid.scrollToIndex(0);
        }
    }

    private ObjectHistory.Filter currentFilter() {
        ObjectHistory.Type selected =
                switch (type.getValue()) {
                    case "Контакт" -> ObjectHistory.Type.CONTACT;
                    case "Домен" -> ObjectHistory.Type.DOMAIN;
                    case "Хост" -> ObjectHistory.Type.HOST;
                    default -> null;
                };
        return new ObjectHistory.Filter(search.getValue(), selected);
    }

    private Stream<ObjectHistory.Entry> fetch(Query<ObjectHistory.Entry, Void> query) {
        if (readError) return Stream.empty();
        try {
            orders =
                    query.getSortOrders().stream()
                            .map(
                                    order ->
                                            new ObjectHistory.Order(
                                                    ObjectHistory.SortField.valueOf(
                                                            order.getSorted()),
                                                    order.getDirection()
                                                            == SortDirection.ASCENDING))
                            .toList();
            return history
                    .list(scope, currentFilter(), orders, query.getOffset(), query.getLimit())
                    .stream();
        } catch (IOException | RuntimeException exception) {
            failed(exception);
            return Stream.empty();
        }
    }

    private int count(Query<ObjectHistory.Entry, Void> query) {
        if (readError) return 0;
        try {
            int matches = history.count(scope, currentFilter());
            int total = history.count(scope, ObjectHistory.Filter.ALL);
            status.setText("Событий: " + matches + " из " + total);
            return matches;
        } catch (IOException | RuntimeException exception) {
            failed(exception);
            return 0;
        }
    }

    /** Stops querying until the user retries, and shows the underlying cause. */
    private void failed(Exception exception) {
        readError = true;
        search.setEnabled(false);
        type.setEnabled(false);
        status.setText("Не удалось прочитать историю из базы SQLite: " + reason(exception));
        status.getElement().setAttribute("role", "alert");
        Ui.alert(status, true);
        retry.setVisible(true);
    }

    /** The driver's message is more specific than the generic wrapper added by ObjectHistory. */
    private static String reason(Exception exception) {
        Throwable source = exception.getCause() == null ? exception : exception.getCause();
        String message = source.getMessage();
        return message == null || message.isBlank()
                ? source.getClass().getSimpleName()
                : message.strip();
    }

    private static String date(Instant value) {
        return value == null ? "—" : DATE.format(value);
    }
}
