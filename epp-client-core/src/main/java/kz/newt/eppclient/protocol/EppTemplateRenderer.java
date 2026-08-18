package kz.newt.eppclient.protocol;

import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.TemplateOutput;
import gg.jte.output.StringOutput;
import java.util.List;
import java.util.UUID;
import kz.newt.eppclient.EppNamespaces;
import kz.newt.eppclient.EppSettings;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.EppTemplateModels;
import kz.newt.eppclient.EppXml;
import kz.newt.eppclient.command.AccountInfo;
import kz.newt.eppclient.command.ContactCheck;
import kz.newt.eppclient.command.ContactDelete;
import kz.newt.eppclient.command.ContactInfo;
import kz.newt.eppclient.command.ContactTransfer;
import kz.newt.eppclient.command.ContactUpdate;
import kz.newt.eppclient.command.DomainCheck;
import kz.newt.eppclient.command.DomainCreate;
import kz.newt.eppclient.command.DomainDelete;
import kz.newt.eppclient.command.DomainInfo;
import kz.newt.eppclient.command.DomainRenew;
import kz.newt.eppclient.command.DomainRestore;
import kz.newt.eppclient.command.DomainTransfer;
import kz.newt.eppclient.command.DomainUpdate;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.command.HostCheck;
import kz.newt.eppclient.command.HostCreate;
import kz.newt.eppclient.command.HostDelete;
import kz.newt.eppclient.command.HostInfo;
import kz.newt.eppclient.command.HostUpdate;
import kz.newt.eppclient.command.PollAck;
import kz.newt.eppclient.command.PollRequest;
import kz.newt.eppclient.command.RawEppCommand;

/**
 * Отображает XML-шаблоны JTE. Каждая спецификация владеет полным набором шаблонов: session, poll,
 * contact, domain, host и account лежат в одном каталоге {@code epp/spec/v<дата>}. Класс команды
 * сопоставляется с шаблоном своей спецификации; версии различаются пакетом, поэтому в switch
 * используются полные имена. Если у команды нет ветки (например, добавлена новая версия, а шаблон
 * забыли), выбрасывается IllegalArgumentException. Новое семейство команд компилятор по-прежнему
 * потребует зарегистрировать в permits интерфейса {@link EppCommand}.
 */
public final class EppTemplateRenderer {
    private static final TemplateEngine ENGINE =
            TemplateEngine.createPrecompiled(ContentType.Plain);

    public String login(
            EppSpecification specification,
            EppSettings settings,
            List<String> objectUris,
            List<String> extensionUris) {
        return render(
                path(specification, "session/login.jte"),
                new EppTemplateModels.Login(
                        settings, objectUris, extensionUris, transactionId("LOGIN")));
    }

    public String logout(EppSpecification specification) {
        return render(
                path(specification, "session/logout.jte"),
                new EppTemplateModels.Logout(transactionId("LOGOUT")));
    }

    public String command(EppCommand<?> command) {
        return command(command, EppNamespaces.canonical());
    }

    public String command(EppCommand<?> command, EppNamespaces namespaces) {
        return switch (command) {
            case RawEppCommand raw -> raw.xml();
            case kz.newt.eppclient.spec.v20250101.ContactCreate create ->
                    render(
                            path(command, "contact/create.jte"),
                            new EppTemplateModels.ContactCreate2025Command(
                                    create, transactionId(command, "CONTACT-CREATE")));
            case kz.newt.eppclient.spec.v20260601.ContactCreate create ->
                    render(
                            path(command, "contact/create.jte"),
                            new EppTemplateModels.ContactCreate2026Command(
                                    create, namespaces, transactionId(command, "CONTACT-CREATE")));
            case kz.newt.eppclient.spec.v20260601.ContactUpdate update ->
                    render(
                            path(command, "contact/update.jte"),
                            new EppTemplateModels.ContactUpdate2026Command(
                                    update, namespaces, transactionId(command, "CONTACT-UPDATE")));
            case ContactUpdate update ->
                    render(
                            path(command, "contact/update.jte"),
                            new EppTemplateModels.ContactUpdateCommand(
                                    update, transactionId(command, "CONTACT-UPDATE")));
            case ContactDelete delete ->
                    render(
                            path(command, "contact/delete.jte"),
                            new EppTemplateModels.ContactDeleteCommand(
                                    delete, transactionId(command, "CONTACT-DELETE")));
            case ContactInfo info ->
                    render(
                            path(command, "contact/info.jte"),
                            new EppTemplateModels.ContactInfoCommand(
                                    info, transactionId(command, "CONTACT-INFO")));
            case ContactCheck check ->
                    render(
                            path(command, "contact/check.jte"),
                            new EppTemplateModels.ContactCheckCommand(
                                    check, transactionId(command, "CONTACT-CHECK")));
            case ContactTransfer transfer ->
                    render(
                            path(command, "contact/transfer.jte"),
                            new EppTemplateModels.ContactTransferCommand(
                                    transfer, transactionId(command, "CONTACT-TRANSFER")));
            case AccountInfo info ->
                    render(
                            path(command, "account/info.jte"),
                            new EppTemplateModels.AccountInfoCommand(
                                    info,
                                    namespaces.uri(EppXml.ACCOUNT_EXTENSION_URI),
                                    transactionId(command, "ACCOUNT-INFO")));
            case PollRequest ignored ->
                    render(
                            path(command, "poll/request.jte"),
                            new EppTemplateModels.PollCommand(
                                    transactionId(command, "POLL-REQUEST")));
            case PollAck ack ->
                    render(
                            path(command, "poll/ack.jte"),
                            new EppTemplateModels.PollAckCommand(
                                    ack, transactionId(command, "POLL-ACK")));
            case DomainRestore restore ->
                    render(
                            path(command, "domain/restore.jte"),
                            new EppTemplateModels.DomainRestoreCommand(
                                    restore, namespaces, transactionId(command, "DOMAIN-RESTORE")));
            case DomainCheck check ->
                    render(
                            path(command, "domain/check.jte"),
                            new EppTemplateModels.DomainCheckCommand(
                                    check, transactionId(command, "DOMAIN-CHECK")));
            case DomainCreate create ->
                    render(
                            path(command, "domain/create.jte"),
                            new EppTemplateModels.DomainCreateCommand(
                                    create, namespaces, transactionId(command, "DOMAIN-CREATE")));
            case kz.newt.eppclient.spec.v20260601.DomainUpdate update ->
                    render(
                            path(command, "domain/update.jte"),
                            new EppTemplateModels.DomainUpdate2026Command(
                                    update, namespaces, transactionId(command, "DOMAIN-UPDATE")));
            case DomainUpdate update ->
                    render(
                            path(command, "domain/update.jte"),
                            new EppTemplateModels.DomainUpdateCommand(
                                    update, namespaces, transactionId(command, "DOMAIN-UPDATE")));
            case DomainDelete delete ->
                    render(
                            path(command, "domain/delete.jte"),
                            new EppTemplateModels.DomainDeleteCommand(
                                    delete, transactionId(command, "DOMAIN-DELETE")));
            case DomainInfo info ->
                    render(
                            path(command, "domain/info.jte"),
                            new EppTemplateModels.DomainInfoCommand(
                                    info, transactionId(command, "DOMAIN-INFO")));
            case DomainRenew renew ->
                    render(
                            path(command, "domain/renew.jte"),
                            new EppTemplateModels.DomainRenewCommand(
                                    renew, transactionId(command, "DOMAIN-RENEW")));
            case DomainTransfer transfer ->
                    render(
                            path(command, "domain/transfer.jte"),
                            new EppTemplateModels.DomainTransferCommand(
                                    transfer, transactionId(command, "DOMAIN-TRANSFER")));
            case HostCheck check ->
                    render(
                            path(command, "host/check.jte"),
                            new EppTemplateModels.HostCheckCommand(
                                    check, transactionId(command, "HOST-CHECK")));
            case HostCreate create ->
                    render(
                            path(command, "host/create.jte"),
                            new EppTemplateModels.HostCreateCommand(
                                    create, transactionId(command, "HOST-CREATE")));
            case HostUpdate update ->
                    render(
                            path(command, "host/update.jte"),
                            new EppTemplateModels.HostUpdateCommand(
                                    update, transactionId(command, "HOST-UPDATE")));
            case HostDelete delete ->
                    render(
                            path(command, "host/delete.jte"),
                            new EppTemplateModels.HostDeleteCommand(
                                    delete, transactionId(command, "HOST-DELETE")));
            case HostInfo info ->
                    render(
                            path(command, "host/info.jte"),
                            new EppTemplateModels.HostInfoCommand(
                                    info, transactionId(command, "HOST-INFO")));
            default ->
                    throw new IllegalArgumentException(
                            "Нет JTE-шаблона для команды: "
                                    + command.operation()
                                    + " "
                                    + command.specification());
        };
    }

    public String hello(EppSpecification specification) {
        return render(path(specification, "session/hello.jte"), new EppTemplateModels.Hello());
    }

    private static String path(EppCommand<?> command, String relativePath) {
        return path(command.specification(), relativePath);
    }

    private static String path(EppSpecification specification, String relativePath) {
        return "epp/spec/v" + specification.id().replace("-", "") + "/" + relativePath;
    }

    private String render(String template, Object model) {
        TemplateOutput output = new StringOutput();
        ENGINE.render(template, model, output);
        return output.toString();
    }

    private static String transactionId(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    private static String transactionId(EppCommand<?> command, String prefix) {
        return EppCommandTransactionIds.id(command, prefix);
    }
}
