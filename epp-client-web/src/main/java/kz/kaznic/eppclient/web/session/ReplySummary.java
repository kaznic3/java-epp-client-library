package kz.kaznic.eppclient.web.session;

import java.time.Instant;
import java.util.List;
import kz.kaznic.eppclient.EppMessageQueue;
import kz.kaznic.eppclient.EppResult;
import kz.kaznic.eppclient.EppWireExchange;
import kz.kaznic.eppclient.EppWireGreeting;
import kz.kaznic.eppclient.profile.v1.AccountInfoResult;
import kz.kaznic.eppclient.profile.v1.RegistryNotice;
import kz.kaznic.eppclient.profile.v1.ServerLocation;
import kz.kaznic.eppclient.response.CheckResult;
import kz.kaznic.eppclient.response.ContactCreateResult;
import kz.kaznic.eppclient.response.ContactInfoResult;
import kz.kaznic.eppclient.response.CreatedResult;
import kz.kaznic.eppclient.response.DomainInfoResult;
import kz.kaznic.eppclient.response.DomainRenewResult;
import kz.kaznic.eppclient.response.EmptyResult;
import kz.kaznic.eppclient.response.HostInfoResult;
import kz.kaznic.eppclient.response.PendingActionResult;
import kz.kaznic.eppclient.response.PollResult;
import kz.kaznic.eppclient.response.TransferResult;

/** Readable text for a server reply: result messages first, then the decoded object data. */
public final class ReplySummary {
    private ReplySummary() {}

    /** Main EPP result code of the exchange, shown as the reply chip. */
    public static String code(EppWireExchange<?> exchange) {
        return String.valueOf(exchange.reply().result().code());
    }

    public static String greeting(EppWireGreeting exchange) {
        var greeting = exchange.greeting();
        return "Сервер: "
                + greeting.serverId()
                + "\nEPP: "
                + String.join(", ", greeting.versions())
                + "\nЯзыки: "
                + String.join(", ", greeting.languages())
                + "\nОбъекты: "
                + String.join(", ", greeting.objectUris())
                + "\nРасширения: "
                + String.join(", ", greeting.extensionUris());
    }

    /**
     * Russian explanation of a common RFC 5730 result code and what to check; empty for codes
     * without a stored explanation.
     */
    public static String explain(int code) {
        return switch (code) {
            case 1000 -> "Команда выполнена успешно.";
            case 1001 ->
                    "Команда принята, действие ожидает обработки (pending). Итог придёт сообщением"
                            + " в очередь poll.";
            case 1300 -> "Команда выполнена; сообщений в очереди нет.";
            case 1301 ->
                    "Команда выполнена; в очереди есть сообщения. После обработки сообщение"
                            + " подтверждается командой poll ack.";
            case 1500 -> "Команда выполнена; сервер завершил сеанс.";
            case 2001 -> "Синтаксическая ошибка команды: XML не соответствует схеме EPP.";
            case 2002 -> "Команда недопустима в текущем состоянии сеанса или объекта.";
            case 2003 -> "Не указан обязательный параметр команды.";
            case 2004 ->
                    "Значение параметра вне допустимого диапазона (период, длина, количество).";
            case 2005 -> "Неверный формат значения параметра (имя, дата, адрес, телефон).";
            case 2104 -> "Ошибка биллинга: проверьте баланс и кредитный лимит (account:info).";
            case 2105 ->
                    "Объект не подлежит продлению: проверьте срок действия, exDate и статусы"
                            + " clientRenewProhibited, serverRenewProhibited.";
            case 2106 ->
                    "Объект не подлежит переносу: проверьте статусы *TransferProhibited и сроки"
                            + " после регистрации или предыдущего переноса.";
            case 2201 ->
                    "Нет прав на операцию: объект обслуживает другой регистратор или операция"
                            + " не разрешена этой учётной записи.";
            case 2202 -> "Неверный authInfo: проверьте код доступа объекта.";
            case 2302 -> "Объект уже существует в реестре.";
            case 2303 -> "Объект не существует: проверьте имя или ID; объект мог быть удалён.";
            case 2304 ->
                    "Статус объекта запрещает операцию: снимите соответствующий"
                            + " clientXxxProhibited (вкладка status) или проверьте server-статусы"
                            + " и pendingDelete, pendingTransfer (info).";
            case 2305 ->
                    "Есть связанные объекты: контакт указан в доменах или хост используется как"
                            + " NS. Сначала отвяжите их (domain:update), затем повторите команду.";
            case 2306 -> "Нарушение политики реестра: значение не допускается правилами реестра.";
            case 2308 ->
                    "Данные не прошли проверку политики реестра (адрес, документ, NS и т. п.).";
            case 2400 ->
                    "Сбой выполнения команды на сервере. Исход может быть неизвестен: проверьте"
                            + " объект командой info перед повтором.";
            case 2500 -> "Ошибка команды; сервер завершил сеанс. Требуется повторный вход.";
            case 2501 -> "Ошибка аутентификации; сервер завершил сеанс. Проверьте логин и пароль.";
            case 2502 -> "Превышен лимит сеансов или частоты команд; сервер завершил сеанс.";
            default -> "";
        };
    }

    public static String of(EppWireExchange<?> exchange) {
        StringBuilder text = new StringBuilder();
        // A Russian explanation of the main code comes first, before the server's own message.
        String explanation = explain(exchange.reply().result().code());
        if (!explanation.isEmpty()) text.append("Пояснение: ").append(explanation).append('\n');
        boolean first = true;
        for (EppResult result : exchange.reply().results()) {
            // The first code is already on the chip; later ones stay next to their message.
            if (!first) text.append(result.code()).append(' ');
            text.append(result.message()).append('\n');
            result.details().forEach(detail -> text.append("  ").append(detail).append('\n'));
            first = false;
        }
        Object data = exchange.reply().data();
        if (data instanceof CheckResult check) {
            check.items()
                    .forEach(
                            item ->
                                    text.append(item.id())
                                            .append(item.available() ? " — свободен" : " — занят")
                                            .append(
                                                    item.reason().isBlank()
                                                            ? ""
                                                            : " (" + item.reason() + ")")
                                            .append('\n'));
        } else if (data instanceof DomainInfoResult info) {
            text.append("Домен: ").append(info.name()).append('\n');
            text.append("ROID: ").append(info.roid()).append('\n');
            text.append("Статусы: ").append(String.join(", ", info.statuses())).append('\n');
            text.append("Регистрант: ").append(info.registrant()).append('\n');
            info.contacts()
                    .forEach(
                            contact ->
                                    text.append("Контакт ")
                                            .append(contact.type())
                                            .append(": ")
                                            .append(contact.id())
                                            .append('\n'));
            text.append("Регистратор: ").append(info.sponsoringClientId()).append('\n');
            text.append("NS: ").append(String.join(", ", info.nameservers())).append('\n');
            if (!info.subordinateHosts().isEmpty())
                text.append("Дочерние хосты: ")
                        .append(String.join(", ", info.subordinateHosts()))
                        .append('\n');
            if (!info.createdAtText().isBlank())
                text.append("Создан: ").append(info.createdAtText()).append('\n');
            else if (info.createdAt() != null)
                text.append("Создан: ").append(info.createdAt()).append('\n');
            if (info.updatedAt() != null)
                text.append("Обновлён: ").append(info.updatedAt()).append('\n');
            if (info.expiresAt() != null)
                text.append("Срок действия: ").append(info.expiresAt()).append('\n');
            if (info.legalInfo() != null) {
                if (!info.legalInfo().registrationPurpose().isBlank())
                    text.append("Назначение: ")
                            .append(info.legalInfo().registrationPurpose())
                            .append('\n');
                info.legalInfo()
                        .signatures()
                        .forEach(
                                signature ->
                                        text.append("Подпись ")
                                                .append(signature.signerRole())
                                                .append(": SHA-256 ")
                                                .append(signature.sha256())
                                                .append('\n'));
            }
            info.extension(ServerLocation.class)
                    .ifPresent(
                            location ->
                                    text.append("Расположение сервера: ")
                                            .append(location.street())
                                            .append(", ")
                                            .append(location.city())
                                            .append(", ")
                                            .append(location.province())
                                            .append('\n'));
            if (info.secDns() != null)
                text.append("DNSSEC: DS ")
                        .append(info.secDns().dsData().size())
                        .append(", DNSKEY ")
                        .append(info.secDns().keyData().size())
                        .append('\n');
            if (!info.rgpStatuses().isEmpty())
                text.append("RGP: ").append(String.join(", ", info.rgpStatuses())).append('\n');
        } else if (data instanceof ContactInfoResult info) {
            text.append("Контакт: ").append(info.id()).append('\n');
            text.append("ROID: ").append(info.roid()).append('\n');
            text.append("Статусы: ").append(String.join(", ", info.statuses())).append('\n');
            text.append("Имя: ").append(info.name()).append('\n');
            if (info.organization() != null && !info.organization().isBlank())
                text.append("Организация: ").append(info.organization()).append('\n');
            text.append("Адрес: ")
                    .append(String.join(", ", info.streets()))
                    .append(", ")
                    .append(info.city())
                    .append(
                            info.province() == null || info.province().isBlank()
                                    ? ""
                                    : ", " + info.province())
                    .append(
                            info.postalCode() == null || info.postalCode().isBlank()
                                    ? ""
                                    : ", " + info.postalCode())
                    .append(", ")
                    .append(info.country())
                    .append('\n');
            text.append("Телефон: ").append(info.voice()).append('\n');
            if (info.fax() != null && !info.fax().isBlank())
                text.append("Факс: ").append(info.fax()).append('\n');
            text.append("Email: ").append(info.email()).append('\n');
            text.append("Регистратор: ").append(info.sponsoringClientId()).append('\n');
            if (info.residenceDetails() != null)
                text.append("Residence Details: ")
                        .append(info.residenceDetails().country())
                        .append(' ')
                        .append(info.residenceDetails().externalIdType())
                        .append(' ')
                        .append(info.residenceDetails().externalIdValue())
                        .append('\n');
        } else if (data instanceof HostInfoResult info) {
            text.append("Хост: ").append(info.name()).append('\n');
            text.append("ROID: ").append(info.roid()).append('\n');
            text.append("Статусы: ").append(String.join(", ", info.statuses())).append('\n');
            info.addresses()
                    .forEach(
                            address ->
                                    text.append("IP: ")
                                            .append(address.ipVersion())
                                            .append(' ')
                                            .append(address.address())
                                            .append('\n'));
            text.append("Регистратор: ").append(info.sponsoringClient()).append('\n');
            if (info.createdAt() != null)
                text.append("Создан: ").append(info.createdAt()).append('\n');
            if (info.updatedAt() != null)
                text.append("Обновлён: ").append(info.updatedAt()).append('\n');
        } else if (data instanceof PollResult poll) {
            text.append("Сообщений в очереди: ").append(poll.count()).append('\n');
            if (poll.messageId() != null && !poll.messageId().isBlank()) {
                text.append("ID сообщения: ").append(poll.messageId()).append('\n');
                // An ack reply names the next message but carries no date or text for it.
                if (poll.queuedAt() != null)
                    text.append("Поставлено в очередь: ").append(poll.queuedAt()).append('\n');
                if (poll.message() != null && !poll.message().isBlank())
                    text.append("Сообщение: ").append(poll.message()).append('\n');
                if (poll.data() != null) appendPollData(text, poll.data());
            }
        } else if (data instanceof AccountInfoResult account) {
            text.append("Баланс: ").append(account.balance()).append('\n');
            text.append("Кредитный лимит: ").append(account.creditLimit()).append('\n');
            text.append("Зарезервировано: ").append(account.lockedAmount()).append('\n');
            account.lockedDomains()
                    .forEach(
                            item ->
                                    text.append("Блокировка: ")
                                            .append(item.domain())
                                            .append(" · ")
                                            .append(item.amount())
                                            .append(" · ")
                                            .append(item.period())
                                            .append(" лет\n"));
        } else if (data instanceof DomainRenewResult renewal) {
            text.append("Домен: ").append(renewal.name()).append('\n');
            text.append("Новая дата окончания (exDate): ").append(renewal.expiresAt()).append('\n');
        } else if (data instanceof ContactCreateResult created) {
            text.append("Создан контакт: ").append(created.id()).append('\n');
            text.append("Дата создания: ").append(created.createdAt()).append('\n');
        } else if (data instanceof CreatedResult created) {
            text.append("Создан: ").append(created.id()).append('\n');
            text.append("Дата создания: ").append(created.createdAt()).append('\n');
            if (created.expiresAt() != null)
                text.append("Дата окончания: ").append(created.expiresAt()).append('\n');
        } else if (data instanceof TransferResult transfer) {
            appendTransfer(text, transfer);
        } else if (data instanceof EmptyResult) {
            // domain:update with rgp:restore answers with rgp:upData; other updates carry nothing.
            var rgp = GenericXmlSummary.rgpUpdateStatuses(exchange.responseXml());
            if (!rgp.isEmpty()) text.append("RGP: ").append(String.join(", ", rgp)).append('\n');
        } else if (data == null) {
            String generic = GenericXmlSummary.from(exchange.responseXml());
            if (!generic.isBlank()) text.append(generic).append('\n');
        }
        // Poll replies show the queue above; any other reply, login included, may carry it too.
        if (!(data instanceof PollResult)) appendQueue(text, exchange.reply().messageQueue());
        return text.toString().trim();
    }

    /** Queue state the server attached to an ordinary reply. */
    private static void appendQueue(StringBuilder text, EppMessageQueue queue) {
        if (queue == null || !queue.hasMessages()) return;
        text.append("Сообщений в очереди: ").append(queue.count()).append('\n');
        if (!queue.messageId().isEmpty())
            text.append("ID сообщения: ").append(queue.messageId()).append('\n');
        if (queue.queuedAt() != null)
            text.append("Поставлено в очередь: ").append(queue.queuedAt()).append('\n');
        if (!queue.message().isEmpty())
            text.append("Сообщение: ").append(queue.message()).append('\n');
    }

    /** Typed payload of a poll message; unknown types keep their record text. */
    private static void appendPollData(StringBuilder text, Object data) {
        switch (data) {
            case RegistryNotice.DomainChange change -> {
                text.append("Реестр изменил статусы домена: ").append(change.domain()).append('\n');
                appendOperationDate(text, change.operationDate());
                appendStatuses(text, "Установлены статусы: ", change.added());
                appendStatuses(text, "Сняты статусы: ", change.removed());
            }
            case RegistryNotice.DomainDeletion deletion -> {
                text.append("Реестр удалил домен: ").append(deletion.domain()).append('\n');
                appendOperationDate(text, deletion.operationDate());
            }
            case TransferResult transfer -> appendTransfer(text, transfer);
            case PendingActionResult pending -> {
                text.append("Отложенное действие: ").append(pending.name()).append('\n');
                text.append("Результат: ")
                        .append(pending.success() ? "выполнено" : "отклонено")
                        .append('\n');
                if (pending.actedAt() != null)
                    text.append("Дата выполнения: ").append(pending.actedAt()).append('\n');
                if (!pending.clientTransactionId().isBlank())
                    text.append("clTRID исходной команды: ")
                            .append(pending.clientTransactionId())
                            .append('\n');
                if (!pending.serverTransactionId().isBlank())
                    text.append("svTRID исходной команды: ")
                            .append(pending.serverTransactionId())
                            .append('\n');
            }
            default -> text.append("Данные: ").append(data).append('\n');
        }
    }

    private static void appendOperationDate(StringBuilder text, Instant operationDate) {
        if (operationDate != null)
            text.append("Дата операции: ").append(operationDate).append('\n');
    }

    private static void appendStatuses(
            StringBuilder text, String label, List<RegistryNotice.Status> statuses) {
        if (statuses.isEmpty()) return;
        text.append(label);
        boolean first = true;
        for (RegistryNotice.Status status : statuses) {
            if (!first) text.append(", ");
            text.append(status.code());
            if (status.description() != null && !status.description().isBlank())
                text.append(" (").append(status.description()).append(')');
            first = false;
        }
        text.append('\n');
    }

    /** Transfer state of a transfer reply or a transfer poll notice. */
    private static void appendTransfer(StringBuilder text, TransferResult transfer) {
        text.append("Объект: ").append(transfer.id()).append('\n');
        text.append("Статус переноса: ").append(transfer.status()).append('\n');
        text.append("Инициатор запроса: ").append(transfer.requestedBy()).append('\n');
        text.append("Дата запроса: ").append(transfer.requestedAt()).append('\n');
        text.append("Регистратор, выполняющий действие: ").append(transfer.actedBy()).append('\n');
        text.append("Срок выполнения действия: ").append(transfer.actionDueAt()).append('\n');
        if (transfer.expiresAt() != null)
            text.append("Дата окончания: ").append(transfer.expiresAt()).append('\n');
    }
}
