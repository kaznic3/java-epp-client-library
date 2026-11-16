package kz.newt.eppclient.web.session;

import kz.newt.eppclient.EppResult;
import kz.newt.eppclient.EppWireExchange;
import kz.newt.eppclient.EppWireGreeting;
import kz.newt.eppclient.kaznic.v2026.AccountInfoResult;
import kz.newt.eppclient.kaznic.v2026.ServerLocation;
import kz.newt.eppclient.response.CheckResult;
import kz.newt.eppclient.response.ContactCreateResult;
import kz.newt.eppclient.response.ContactInfoResult;
import kz.newt.eppclient.response.CreatedResult;
import kz.newt.eppclient.response.DomainInfoResult;
import kz.newt.eppclient.response.DomainRenewResult;
import kz.newt.eppclient.response.HostInfoResult;
import kz.newt.eppclient.response.PollResult;
import kz.newt.eppclient.response.TransferResult;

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

    public static String of(EppWireExchange<?> exchange) {
        StringBuilder text = new StringBuilder();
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
                if (poll.data() != null) text.append("Данные: ").append(poll.data()).append('\n');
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
            text.append("Объект: ").append(transfer.id()).append('\n');
            text.append("Статус переноса: ").append(transfer.status()).append('\n');
            text.append("Инициатор запроса: ").append(transfer.requestedBy()).append('\n');
            text.append("Дата запроса: ").append(transfer.requestedAt()).append('\n');
            text.append("Регистратор, выполняющий действие: ")
                    .append(transfer.actedBy())
                    .append('\n');
            text.append("Срок выполнения действия: ").append(transfer.actionDueAt()).append('\n');
        } else if (data == null) {
            String generic = GenericXmlSummary.from(exchange.responseXml());
            if (!generic.isBlank()) text.append(generic).append('\n');
        }
        return text.toString().trim();
    }
}
