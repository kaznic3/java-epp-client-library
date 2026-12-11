package kz.kaznic.eppclient.web.session;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import kz.kaznic.eppclient.EppMessageQueue;
import kz.kaznic.eppclient.EppReply;
import kz.kaznic.eppclient.EppWireDecodeException;
import kz.kaznic.eppclient.EppWireExchange;
import kz.kaznic.eppclient.profile.v1.RegistryNotice;
import kz.kaznic.eppclient.response.PendingActionResult;
import kz.kaznic.eppclient.response.PollResult;
import kz.kaznic.eppclient.response.TransferResult;
import kz.kaznic.eppclient.xml.RawResponseXml;

/** Readable Russian text for registry poll messages, for the journal and the message store. */
public final class PollMessageText {
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault());

    /**
     * What a poll message is about.
     *
     * @param kind short type, such as «Изменение статусов»
     * @param object domain or contact the message concerns; empty when unknown
     * @param summary one readable sentence or a few lines
     */
    public record Description(String kind, String object, String summary) {}

    private PollMessageText() {}

    /** Describes typed poll data; {@code message} is the server's msg text, shown when unknown. */
    public static Description describe(Object data, String message) {
        String text = message == null ? "" : message.strip();
        return switch (data) {
            case RegistryNotice.DomainChange change -> {
                StringBuilder summary = new StringBuilder("Реестр изменил статусы домена ");
                summary.append(change.domain()).append('.');
                if (!change.added().isEmpty())
                    summary.append(" Установлены: ").append(statuses(change.added())).append('.');
                if (!change.removed().isEmpty())
                    summary.append(" Сняты: ").append(statuses(change.removed())).append('.');
                yield new Description(
                        "Изменение статусов",
                        change.domain(),
                        summary + when(change.operationDate()) + note(text));
            }
            case RegistryNotice.DomainDeletion deletion ->
                    new Description(
                            "Удаление",
                            deletion.domain(),
                            "Реестр удалил домен "
                                    + deletion.domain()
                                    + "."
                                    + when(deletion.operationDate())
                                    + note(text));
            case TransferResult transfer -> {
                StringBuilder summary =
                        new StringBuilder("Перенос ")
                                .append(transfer.id())
                                .append(": ")
                                .append(transferStatus(transfer.status()))
                                .append('.');
                if (!blank(transfer.requestedBy()))
                    summary.append(" Запросил: ")
                            .append(transfer.requestedBy())
                            .append(at(transfer.requestedAt()))
                            .append('.');
                if (!blank(transfer.actedBy()))
                    summary.append(" Решение: ")
                            .append(transfer.actedBy())
                            .append(
                                    transfer.actionDueAt() == null
                                            ? ""
                                            : ", срок " + DATE.format(transfer.actionDueAt()))
                            .append('.');
                if (transfer.expiresAt() != null)
                    summary.append(" Срок регистрации: ")
                            .append(DATE.format(transfer.expiresAt()))
                            .append('.');
                yield new Description("Перенос", transfer.id(), summary + note(text));
            }
            case PendingActionResult pending ->
                    new Description(
                            "Отложенное действие",
                            pending.name(),
                            "Отложенное действие для "
                                    + pending.name()
                                    + (pending.success() ? " выполнено" : " не выполнено")
                                    + at(pending.actedAt())
                                    + "."
                                    + note(text));
            case null, default ->
                    new Description(
                            "Сообщение", "", text.isEmpty() ? "Сообщение без текста" : text);
        };
    }

    /** The message a poll req reply carries; null for 1300 or a reply without a message ID. */
    static PollMessages.Received received(EppWireExchange<?> exchange, Instant receivedAt) {
        EppReply<?> reply = exchange.reply();
        String id = "";
        Instant queuedAt = null;
        String message = "";
        Object data = null;
        if (reply.data() instanceof PollResult poll) {
            id = poll.messageId();
            queuedAt = poll.queuedAt();
            message = poll.message();
            data = poll.data();
        }
        EppMessageQueue queue = reply.messageQueue();
        if (queue != null) {
            if (blank(id)) id = queue.messageId();
            if (queuedAt == null) queuedAt = queue.queuedAt();
            if (blank(message)) message = queue.message();
        }
        if (blank(id)) return null;
        Description description = describe(data, message);
        return new PollMessages.Received(
                id.strip(),
                queuedAt,
                message == null ? "" : message.strip(),
                description,
                exchange.responseXml(),
                receivedAt);
    }

    /**
     * A message whose reply could not be decoded: kept with its raw XML so that it can be read
     * after ack. Null when the reply carries no message ID.
     */
    static PollMessages.Received received(EppWireDecodeException failure, Instant receivedAt) {
        EppMessageQueue queue = failure.messageQueue();
        if (queue == null) queue = RawResponseXml.messageQueue(failure.responseXml());
        if (queue == null || queue.messageId().isEmpty()) return null;
        return new PollMessages.Received(
                queue.messageId(),
                queue.queuedAt(),
                queue.message(),
                new Description(
                        "Не разобрано",
                        "",
                        (queue.message().isEmpty() ? "Сообщение без текста" : queue.message())
                                + "\nДанные сообщения не распознаны; см. XML ответа."),
                failure.responseXml(),
                receivedAt);
    }

    private static String statuses(List<RegistryNotice.Status> statuses) {
        return statuses.stream()
                .map(
                        status ->
                                blank(status.description())
                                        ? status.code()
                                        : status.code() + " (" + status.description().strip() + ")")
                .collect(Collectors.joining(", "));
    }

    private static String transferStatus(String status) {
        if (status == null) return "состояние не указано";
        return switch (status) {
            case "pending" -> "ожидает решения";
            case "clientApproved" -> "подтверждён регистратором";
            case "clientRejected" -> "отклонён регистратором";
            case "clientCancelled" -> "отменён запросившим регистратором";
            case "serverApproved" -> "подтверждён реестром";
            case "serverCancelled" -> "отменён реестром";
            default -> "состояние " + status;
        };
    }

    private static String when(Instant date) {
        return date == null ? "" : " Время операции: " + DATE.format(date) + ".";
    }

    private static String at(Instant date) {
        return date == null ? "" : " " + DATE.format(date);
    }

    private static String note(String message) {
        return message.isEmpty() ? "" : "\nТекст реестра: " + message;
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
