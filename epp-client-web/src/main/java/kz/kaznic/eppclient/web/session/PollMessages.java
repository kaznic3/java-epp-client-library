package kz.kaznic.eppclient.web.session;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.sqlite.SQLiteConfig;

/**
 * Registry poll messages kept in {@code poll-messages.sqlite} next to the object history. After
 * poll ack the server forgets a message, so it is stored here first: its ID, text, readable
 * description and the response XML (a poll reply carries no credentials). A message is identified
 * by its msgID within the scope of one registrar session (host, port, profile, login).
 */
public final class PollMessages {
    /**
     * A message as read with poll req.
     *
     * @param messageId msgID of the message
     * @param queuedAt qDate, or null when absent
     * @param text msg text from the server; may be empty
     * @param description readable type, object and summary
     * @param responseXml the poll req response
     * @param receivedAt when this client read it
     */
    public record Received(
            String messageId,
            Instant queuedAt,
            String text,
            PollMessageText.Description description,
            String responseXml,
            Instant receivedAt) {
        public Received {
            if (messageId == null || messageId.isBlank())
                throw new IllegalArgumentException("msgID is required");
            text = text == null ? "" : text;
            responseXml = responseXml == null ? "" : responseXml;
        }
    }

    /** A stored message; {@code ackedAt} is null until poll ack succeeded. */
    public record Message(
            long id,
            String messageId,
            Instant queuedAt,
            String text,
            String kind,
            String object,
            String summary,
            String responseXml,
            Instant receivedAt,
            Instant ackedAt) {
        public boolean acknowledged() {
            return ackedAt != null;
        }
    }

    private static final String TABLE = "poll_messages";
    private static final String SCOPE = "host = ? AND port = ? AND profile = ? AND login = ?";
    private static final int SCHEMA = 1;
    private final Path database;
    private boolean initialized;

    public PollMessages(Path directory) {
        database = directory.toAbsolutePath().normalize().resolve("poll-messages.sqlite");
    }

    public Path database() {
        return database;
    }

    public synchronized void initialize() throws IOException {
        if (initialized) return;
        try {
            Files.createDirectories(database.getParent());
            AccountStore.restrictToUser(database.getParent());
            try (Connection connection = connect(true);
                    Statement sql = connection.createStatement()) {
                int version;
                try (ResultSet result = sql.executeQuery("PRAGMA user_version")) {
                    result.next();
                    version = result.getInt(1);
                }
                if (version > SCHEMA)
                    throw new SQLException("Unsupported poll message schema version " + version);
                if (version == 0) {
                    sql.executeUpdate(
                            "CREATE TABLE IF NOT EXISTS "
                                    + TABLE
                                    + " (message_row INTEGER PRIMARY KEY, host TEXT NOT NULL, port"
                                    + " INTEGER NOT NULL, profile TEXT NOT NULL, login TEXT NOT"
                                    + " NULL, msg_id TEXT NOT NULL, queued_at INTEGER, message"
                                    + " TEXT NOT NULL, kind TEXT NOT NULL, object TEXT NOT NULL,"
                                    + " summary TEXT NOT NULL, raw_xml TEXT NOT NULL, received_at"
                                    + " INTEGER NOT NULL, acked_at INTEGER, UNIQUE (host, port,"
                                    + " profile, login, msg_id))");
                    sql.executeUpdate(
                            "CREATE INDEX IF NOT EXISTS poll_scope_received ON "
                                    + TABLE
                                    + " (host, port, profile, login, received_at DESC)");
                    sql.executeUpdate("PRAGMA user_version = " + SCHEMA);
                }
                connection.commit();
            }
        } catch (SQLException exception) {
            throw failure(exception);
        }
        // Poll replies name the registrar's objects and contacts: the file is the user's only.
        AccountStore.restrictToUser(database);
        initialized = true;
    }

    /**
     * Stores a message read with poll req. A message read again (its ack did not reach the server)
     * keeps its first record.
     *
     * @return true when the message was not stored before
     */
    public boolean store(ObjectHistory.Scope scope, Received message) throws IOException {
        initialize();
        try (Connection connection = connect(true);
                PreparedStatement sql =
                        connection.prepareStatement(
                                "INSERT INTO "
                                        + TABLE
                                        + " (host, port, profile, login, msg_id, queued_at,"
                                        + " message, kind, object, summary, raw_xml, received_at)"
                                        + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) ON"
                                        + " CONFLICT (host, port, profile, login, msg_id) DO"
                                        + " NOTHING")) {
            bindScope(sql, scope);
            sql.setString(5, message.messageId().strip());
            if (message.queuedAt() == null) sql.setNull(6, Types.INTEGER);
            else sql.setLong(6, message.queuedAt().toEpochMilli());
            sql.setString(7, message.text());
            sql.setString(8, message.description().kind());
            sql.setString(9, message.description().object());
            sql.setString(10, message.description().summary());
            sql.setString(11, message.responseXml());
            sql.setLong(12, message.receivedAt().toEpochMilli());
            boolean added = sql.executeUpdate() > 0;
            connection.commit();
            return added;
        } catch (SQLException exception) {
            throw failure(exception);
        }
    }

    /** Marks a stored message as acknowledged on the server; an unknown msgID is ignored. */
    public void acknowledged(ObjectHistory.Scope scope, String messageId, Instant at)
            throws IOException {
        initialize();
        try (Connection connection = connect(true);
                PreparedStatement sql =
                        connection.prepareStatement(
                                "UPDATE "
                                        + TABLE
                                        + " SET acked_at = ? WHERE "
                                        + SCOPE
                                        + " AND msg_id = ? AND acked_at IS NULL")) {
            sql.setLong(1, at.toEpochMilli());
            sql.setString(2, scope.host());
            sql.setInt(3, scope.port());
            sql.setString(4, scope.profile());
            sql.setString(5, scope.login());
            sql.setString(6, messageId.strip());
            sql.executeUpdate();
            connection.commit();
        } catch (SQLException exception) {
            throw failure(exception);
        }
    }

    /** Newest first; {@code pendingOnly} leaves out acknowledged messages. */
    public List<Message> list(ObjectHistory.Scope scope, boolean pendingOnly, int offset, int limit)
            throws IOException {
        if (offset < 0 || limit < 1) throw new IllegalArgumentException("Invalid message page");
        initialize();
        try (Connection connection = connect(false);
                PreparedStatement sql =
                        connection.prepareStatement(
                                "SELECT message_row, msg_id, queued_at, message, kind, object,"
                                        + " summary, raw_xml, received_at, acked_at FROM "
                                        + TABLE
                                        + where(pendingOnly)
                                        + " ORDER BY received_at DESC, message_row DESC LIMIT ?"
                                        + " OFFSET ?")) {
            bindScope(sql, scope);
            sql.setInt(5, limit);
            sql.setInt(6, offset);
            List<Message> messages = new ArrayList<>();
            try (ResultSet row = sql.executeQuery()) {
                while (row.next())
                    messages.add(
                            new Message(
                                    row.getLong(1),
                                    row.getString(2),
                                    instant(row, 3),
                                    row.getString(4),
                                    row.getString(5),
                                    row.getString(6),
                                    row.getString(7),
                                    row.getString(8),
                                    Instant.ofEpochMilli(row.getLong(9)),
                                    instant(row, 10)));
            }
            connection.commit();
            return List.copyOf(messages);
        } catch (SQLException exception) {
            throw failure(exception);
        }
    }

    public int count(ObjectHistory.Scope scope, boolean pendingOnly) throws IOException {
        initialize();
        try (Connection connection = connect(false);
                PreparedStatement sql =
                        connection.prepareStatement(
                                "SELECT COUNT(*) FROM " + TABLE + where(pendingOnly))) {
            bindScope(sql, scope);
            int count;
            try (ResultSet row = sql.executeQuery()) {
                row.next();
                count = (int) Math.min(row.getLong(1), Integer.MAX_VALUE);
            }
            connection.commit();
            return count;
        } catch (SQLException exception) {
            throw failure(exception);
        }
    }

    private static String where(boolean pendingOnly) {
        return " WHERE " + SCOPE + (pendingOnly ? " AND acked_at IS NULL" : "");
    }

    private static Instant instant(ResultSet row, int column) throws SQLException {
        long value = row.getLong(column);
        return row.wasNull() ? null : Instant.ofEpochMilli(value);
    }

    private static void bindScope(PreparedStatement sql, ObjectHistory.Scope scope)
            throws SQLException {
        sql.setString(1, scope.host());
        sql.setInt(2, scope.port());
        sql.setString(3, scope.profile());
        sql.setString(4, scope.login());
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

    private static IOException failure(Exception exception) {
        return new IOException(
                "Не удалось открыть или обработать базу сообщений реестра SQLite.", exception);
    }
}
