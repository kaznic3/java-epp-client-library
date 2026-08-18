package kz.newt.eppclient;

import java.io.IOException;
import java.util.Objects;
import java.util.Optional;

/**
 * An EPP client failure with an explicit recovery policy. Preflight failures keep the socket
 * usable; protocol failures do not.
 */
public final class EppClientException extends IOException {
    private final EppFailureCategory category;
    private final boolean sessionCorrupted;
    private final transient String responseXml;

    public EppClientException(
            EppFailureCategory category, String message, boolean sessionCorrupted) {
        this(category, message, sessionCorrupted, null, null);
    }

    public EppClientException(
            EppFailureCategory category,
            String message,
            boolean sessionCorrupted,
            Throwable cause) {
        this(category, message, sessionCorrupted, cause, null);
    }

    public EppClientException(
            EppFailureCategory category,
            String message,
            boolean sessionCorrupted,
            Throwable cause,
            String responseXml) {
        super(message, cause);
        this.category = Objects.requireNonNull(category, "category");
        this.sessionCorrupted = sessionCorrupted;
        this.responseXml = responseXml;
    }

    public EppFailureCategory category() {
        return category;
    }

    public boolean sessionCorrupted() {
        return sessionCorrupted;
    }

    /**
     * Ответ сервера, который не удалось разобрать, с уже скрытыми секретами. Пуст, если до ответа
     * дело не дошло: команда отклонена до отправки или соединение оборвалось.
     */
    public Optional<String> responseXml() {
        return Optional.ofNullable(responseXml);
    }
}
