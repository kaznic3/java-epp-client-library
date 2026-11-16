package kz.newt.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridSortOrder;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.provider.CallbackDataProvider;
import com.vaadin.flow.data.provider.DataProvider;
import com.vaadin.flow.data.provider.Query;
import com.vaadin.flow.data.provider.SortDirection;
import com.vaadin.flow.data.value.ValueChangeMode;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Stream;
import kz.newt.eppclient.web.session.ObjectHistory;

/** A searchable event log backed by paged SQL queries. */
final class ObjectHistoryDialog extends Dialog {
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss").withZone(ZoneId.systemDefault());
    private final TextField search = new TextField("ID / имя");
    private final Select<String> type = new Select<>();
    private final Grid<ObjectHistory.Entry> grid = new Grid<>(ObjectHistory.Entry.class, false);
    private final Span status = new Span();
    private final ObjectHistory history;
    private final ObjectHistory.Scope scope;
    private CallbackDataProvider<ObjectHistory.Entry, Void> data;
    private boolean readError;

    ObjectHistoryDialog(ObjectHistory history, ObjectHistory.Scope scope) {
        this.history = history;
        this.scope = scope;
        setHeaderTitle("История действий");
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
        VerticalLayout content = new VerticalLayout(context, filters, status, grid);
        content.setSizeFull();
        content.setPadding(false);
        content.expand(grid);
        add(content);
        getFooter().add(new Button("Закрыть", event -> close()));
        try {
            history.initialize();
            data = DataProvider.fromCallbacks(this::fetch, this::count);
            grid.setDataProvider(data);
        } catch (IOException | RuntimeException exception) {
            failed();
        }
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
            List<ObjectHistory.Order> orders =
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
            failed();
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
            failed();
            return 0;
        }
    }

    private void failed() {
        readError = true;
        search.setEnabled(false);
        type.setEnabled(false);
        status.setText("Не удалось прочитать историю. Проверьте доступность базы SQLite.");
        status.getElement().setAttribute("role", "alert");
    }

    private static String date(Instant value) {
        return value == null ? "—" : DATE.format(value);
    }
}
