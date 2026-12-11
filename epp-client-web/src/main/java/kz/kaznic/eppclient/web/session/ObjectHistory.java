package kz.kaznic.eppclient.web.session;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import kz.kaznic.eppclient.EppWireExchange;
import kz.kaznic.eppclient.command.DomainNames;
import kz.kaznic.eppclient.xml.ContactWire;
import kz.kaznic.eppclient.xml.DomainWire;
import kz.kaznic.eppclient.xml.EppWire;
import kz.kaznic.eppclient.xml.HostWire;
import kz.kaznic.eppclient.xml.RgpWire;
import kz.kaznic.eppclient.xml.SecureXml;
import org.sqlite.SQLiteConfig;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * Append-only, local history. Retains identifiers and action metadata, never XML or credentials.
 */
public final class ObjectHistory {
    public record Scope(String host, int port, String profile, String login) {
        public Scope {
            host = host.trim().toLowerCase(Locale.ROOT);
        }
    }

    public enum Type {
        CONTACT("Контакт", ContactWire.CONTACT, "id"),
        DOMAIN("Домен", DomainWire.DOMAIN, "name"),
        HOST("Хост", HostWire.HOST, "name");

        private final String label;
        final String namespace;
        final String identifier;

        Type(String label, String namespace, String identifier) {
            this.label = label;
            this.namespace = namespace;
            this.identifier = identifier;
        }

        public String label() {
            return label;
        }

        String normalize(String value) {
            return this == CONTACT ? value.trim() : DomainNames.normalize(value, "object name");
        }
    }

    /**
     * Stored by name in a TEXT column, so new constants need no schema change. Constants must not
     * be renamed or removed: existing rows refer to them.
     */
    public enum Action {
        CREATE("Создание"),
        UPDATE("Обновление"),
        DELETE("Удаление"),
        RENEW("Продление"),
        /** RFC 3915 domain:update carrying rgp:restore op="request". */
        RESTORE_REQUEST("Восстановление: запрос"),
        /** RFC 3915 domain:update carrying rgp:restore op="report". */
        RESTORE_REPORT("Восстановление: отчёт"),
        TRANSFER_QUERY("Перенос: статус"),
        TRANSFER_REQUEST("Перенос: запрос"),
        TRANSFER_CANCEL("Перенос: отмена"),
        TRANSFER_APPROVE("Перенос: подтверждение"),
        TRANSFER_REJECT("Перенос: отклонение");

        private final String label;

        Action(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public record Entry(
            long id,
            Scope scope,
            Type type,
            String identifier,
            Action action,
            Instant occurredAt) {}

    public record Filter(String search, Type type) {
        public static final Filter ALL = new Filter("", null);

        public Filter {
            search = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        }
    }

    /** SQL sort expressions are selected from this enum, never from UI input. */
    public enum SortField {
        TYPE(labelOrder("object_type", Type.values())),
        IDENTIFIER("identifier COLLATE NOCASE"),
        ACTION(labelOrder("action", Action.values())),
        DATE("occurred_at");

        private final String sql;

        SortField(String sql) {
            this.sql = sql;
        }
    }

    public record Order(SortField field, boolean ascending) {}

    private record Operation(Type type, Action action, String identifier) {}

    private static final String TABLE = "object_history_events";
    private static final String SCOPE = "host = ? AND port = ? AND profile = ? AND login = ?";
    private static final String COLUMNS = "event_id, object_type, identifier, action, occurred_at";
    private final Path database;
    private final Path legacyFile;
    private boolean initialized;

    public ObjectHistory(Path directory) {
        database = directory.toAbsolutePath().normalize().resolve("object-history.sqlite");
        legacyFile = database.resolveSibling("object-history.properties");
    }

    /** Initializes SQL history without importing summaries from previous storage formats. */
    public synchronized void initialize() throws IOException {
        if (initialized) return;
        Files.createDirectories(database.getParent());
        AccountStore.restrictToUser(database.getParent());
        try (Connection connection = connect(true)) {
            try (Statement sql = connection.createStatement()) {
                int version;
                try (ResultSet result = sql.executeQuery("PRAGMA user_version")) {
                    result.next();
                    version = result.getInt(1);
                }
                if (version != 0 && version != 1)
                    throw new SQLException("Unsupported history schema version");
                if (version == 0) {
                    sql.executeUpdate(
                            "CREATE TABLE IF NOT EXISTS "
                                    + TABLE
                                    + " (event_id INTEGER PRIMARY KEY, host TEXT NOT NULL, port"
                                    + " INTEGER NOT NULL, profile TEXT NOT NULL, login TEXT NOT"
                                    + " NULL, object_type TEXT NOT NULL, identifier TEXT NOT NULL,"
                                    + " search_identifier TEXT NOT NULL, search_unicode TEXT NOT"
                                    + " NULL, action TEXT NOT NULL, occurred_at INTEGER NOT NULL)");
                    sql.executeUpdate(
                            "CREATE INDEX IF NOT EXISTS history_scope_date ON "
                                    + TABLE
                                    + " (host, port, profile, login, occurred_at DESC, event_id"
                                    + " DESC)");
                    sql.executeUpdate(
                            "CREATE INDEX IF NOT EXISTS history_scope_object ON "
                                    + TABLE
                                    + " (host, port, profile, login, object_type, identifier)");
                    sql.executeUpdate("PRAGMA user_version = 1");
                }
                // Column validation precedes removal of the previous file and also runs on reopen.
                try (ResultSet ignored =
                        sql.executeQuery(
                                "SELECT "
                                        + COLUMNS
                                        + ", search_identifier, search_unicode FROM "
                                        + TABLE
                                        + " WHERE "
                                        + SCOPE.replace("?", "NULL")
                                        + " LIMIT 0")) {
                    // Preparing and executing the query validates the schema.
                }
            }
            connection.commit();
        } catch (SQLException exception) {
            throw databaseFailure(exception);
        }
        Files.deleteIfExists(legacyFile);
        // The history names the registrar's login, server and objects: the file is the user's only.
        AccountStore.restrictToUser(database);
        initialized = true;
    }

    public List<Entry> list(Scope scope, Filter filter, List<Order> orders, int offset, int limit)
            throws IOException {
        if (offset < 0 || limit < 1) throw new IllegalArgumentException("Invalid history page");
        initialize();
        String orderBy =
                (orders.isEmpty() ? List.of(new Order(SortField.DATE, false)) : orders)
                        .stream()
                                .map(
                                        order ->
                                                order.field().sql
                                                        + (order.ascending() ? " ASC" : " DESC"))
                                .collect(Collectors.joining(", "));
        String query =
                "SELECT "
                        + COLUMNS
                        + " FROM "
                        + TABLE
                        + where(filter)
                        + " ORDER BY "
                        + orderBy
                        + ", event_id DESC LIMIT ? OFFSET ?";
        try (Connection connection = connect(false);
                PreparedStatement sql = connection.prepareStatement(query)) {
            int index = bind(sql, scope, filter);
            sql.setInt(index++, limit);
            sql.setInt(index, offset);
            List<Entry> entries = new ArrayList<>();
            try (ResultSet result = sql.executeQuery()) {
                while (result.next())
                    entries.add(
                            new Entry(
                                    result.getLong("event_id"),
                                    scope,
                                    Type.valueOf(result.getString("object_type")),
                                    result.getString("identifier"),
                                    Action.valueOf(result.getString("action")),
                                    Instant.ofEpochMilli(result.getLong("occurred_at"))));
            }
            connection.commit();
            return List.copyOf(entries);
        } catch (SQLException | IllegalArgumentException exception) {
            throw databaseFailure(exception);
        }
    }

    public int count(Scope scope, Filter filter) throws IOException {
        initialize();
        try (Connection connection = connect(false);
                PreparedStatement sql =
                        connection.prepareStatement(
                                "SELECT COUNT(*) FROM " + TABLE + where(filter))) {
            bind(sql, scope, filter);
            int count;
            try (ResultSet result = sql.executeQuery()) {
                result.next();
                count = (int) Math.min(result.getLong(1), Integer.MAX_VALUE);
            }
            connection.commit();
            return count;
        } catch (SQLException exception) {
            throw databaseFailure(exception);
        }
    }

    public void record(Scope scope, EppWireExchange<?> exchange) throws IOException {
        record(
                scope,
                exchange.requestXml(),
                exchange.responseXml(),
                exchange.reply().isSuccess(),
                Instant.now());
    }

    // Allows offline checks without opening a registry connection.
    void record(Scope scope, String request, String response, boolean success, Instant confirmedAt)
            throws IOException {
        if (!success) return;
        Operation operation = operation(request);
        if (operation == null) return;
        Instant occurredAt =
                operation.action() == Action.CREATE
                        ? creationDate(response, operation.type(), confirmedAt)
                        : confirmedAt;
        initialize();
        try (Connection connection = connect(true);
                PreparedStatement sql =
                        connection.prepareStatement(
                                "INSERT INTO "
                                        + TABLE
                                        + " (host, port, profile, login, object_type, identifier,"
                                        + " search_identifier, search_unicode, action, occurred_at)"
                                        + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            bindScope(sql, scope);
            sql.setString(5, operation.type().name());
            sql.setString(6, operation.identifier());
            sql.setString(7, operation.identifier().toLowerCase(Locale.ROOT));
            sql.setString(
                    8,
                    (operation.type() == Type.CONTACT
                                    ? operation.identifier()
                                    : DomainNames.toUnicode(operation.identifier()))
                            .toLowerCase(Locale.ROOT));
            sql.setString(9, operation.action().name());
            sql.setLong(10, occurredAt.toEpochMilli());
            sql.executeUpdate();
            connection.commit();
        } catch (SQLException exception) {
            throw databaseFailure(exception);
        }
    }

    private Connection connect(boolean write) throws SQLException {
        SQLiteConfig config = new SQLiteConfig();
        config.setBusyTimeout(5000);
        config.setTransactionMode(
                write
                        ? SQLiteConfig.TransactionMode.IMMEDIATE
                        : SQLiteConfig.TransactionMode.DEFERRED);
        Connection connection = config.createConnection("jdbc:sqlite:" + database);
        try {
            connection.setAutoCommit(false);
            return connection;
        } catch (SQLException exception) {
            connection.close();
            throw exception;
        }
    }

    private static String where(Filter filter) {
        return " WHERE "
                + SCOPE
                + (filter.type() == null ? "" : " AND object_type = ?")
                + (filter.search().isEmpty()
                        ? ""
                        : " AND (search_identifier LIKE ? ESCAPE '\\' OR search_unicode LIKE ?"
                                + " ESCAPE '\\')");
    }

    private static int bind(PreparedStatement sql, Scope scope, Filter filter) throws SQLException {
        bindScope(sql, scope);
        int index = 5;
        if (filter.type() != null) sql.setString(index++, filter.type().name());
        if (!filter.search().isEmpty()) {
            String pattern =
                    "%"
                            + filter.search()
                                    .replace("\\", "\\\\")
                                    .replace("%", "\\%")
                                    .replace("_", "\\_")
                            + "%";
            sql.setString(index++, pattern);
            sql.setString(index++, pattern);
        }
        return index;
    }

    private static void bindScope(PreparedStatement sql, Scope scope) throws SQLException {
        sql.setString(1, scope.host());
        sql.setInt(2, scope.port());
        sql.setString(3, scope.profile());
        sql.setString(4, scope.login());
    }

    private static String labelOrder(String column, Enum<?>[] values) {
        return "CASE "
                + column
                + Arrays.stream(values)
                        .map(
                                value ->
                                        " WHEN '"
                                                + value.name()
                                                + "' THEN '"
                                                + (value instanceof Type type
                                                        ? type.label()
                                                        : ((Action) value).label())
                                                + "'")
                        .collect(Collectors.joining())
                + " END";
    }

    private static IOException databaseFailure(Exception exception) {
        return new IOException("Не удалось открыть или обработать базу истории SQLite.", exception);
    }

    private static Operation operation(String xml) {
        try {
            ManualXmlInspector.inspect(xml);
            Element command =
                    child(SecureXml.parse(xml).getDocumentElement(), EppWire.EPP, "command");
            // poll (including ack) is a message queue operation, not an object operation.
            for (String name : List.of("create", "update", "delete", "renew", "transfer")) {
                Element wrapper = child(command, EppWire.EPP, name);
                if (wrapper == null) continue;
                // Only one object payload is supported, including for handwritten XML.
                Element object = null;
                for (Node node = wrapper.getFirstChild();
                        node != null;
                        node = node.getNextSibling())
                    if (node instanceof Element element) {
                        if (object != null) return null;
                        object = element;
                    }
                if (object == null || !name.equals(object.getLocalName())) return null;
                for (Type type : Type.values()) {
                    if (!type.namespace.equals(object.getNamespaceURI())) continue;
                    Action action;
                    if (name.equals("transfer")) {
                        if (type == Type.HOST) return null;
                        action =
                                switch (wrapper.getAttribute("op")) {
                                    case "query" -> Action.TRANSFER_QUERY;
                                    case "request" -> Action.TRANSFER_REQUEST;
                                    case "cancel" -> Action.TRANSFER_CANCEL;
                                    case "approve" -> Action.TRANSFER_APPROVE;
                                    case "reject" -> Action.TRANSFER_REJECT;
                                    default -> null;
                                };
                        if (action == null) return null;
                    } else if (name.equals("renew")) {
                        // RFC 5731 defines renew for domains only.
                        if (type != Type.DOMAIN) return null;
                        action = Action.RENEW;
                    } else if (name.equals("update") && type == Type.DOMAIN) {
                        action = restoreAction(command);
                        if (action == null) action = Action.UPDATE;
                    } else action = Action.valueOf(name.toUpperCase(Locale.ROOT));
                    Element id = child(object, type.namespace, type.identifier);
                    if (id == null || id.getTextContent().isBlank()) return null;
                    return new Operation(type, action, type.normalize(id.getTextContent()));
                }
            }
        } catch (RuntimeException ignored) {
            // Unrecognized XML cannot turn an EPP success into a failure.
        }
        return null;
    }

    /** Returns the RGP restore carried in the command extension, or null for a plain update. */
    private static Action restoreAction(Element command) {
        Element update =
                child(child(command, EppWire.EPP, "extension"), RgpWire.NAMESPACE, "update");
        Element restore = child(update, RgpWire.NAMESPACE, "restore");
        if (restore == null) return null;
        return switch (restore.getAttribute("op")) {
            case "request" -> Action.RESTORE_REQUEST;
            case "report" -> Action.RESTORE_REPORT;
            default -> null;
        };
    }

    private static Instant creationDate(String xml, Type type, Instant fallback) {
        try {
            Element response =
                    child(SecureXml.parse(xml).getDocumentElement(), EppWire.EPP, "response");
            Element data =
                    child(child(response, EppWire.EPP, "resData"), type.namespace, "creData");
            Element date = child(data, type.namespace, "crDate");
            if (date != null) return Instant.parse(date.getTextContent().trim());
        } catch (RuntimeException ignored) {
            // Some registries omit creation data; confirmation time is still known.
        }
        return fallback;
    }

    private static Element child(Element parent, String namespace, String name) {
        if (parent == null) return null;
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling())
            if (node instanceof Element element
                    && namespace.equals(element.getNamespaceURI())
                    && name.equals(element.getLocalName())) return element;
        return null;
    }
}
