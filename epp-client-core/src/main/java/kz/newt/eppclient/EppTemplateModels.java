package kz.newt.eppclient;

import kz.newt.eppclient.command.ContactDelete;
import kz.newt.eppclient.command.ContactInfo;
import kz.newt.eppclient.command.ContactUpdate;
import kz.newt.eppclient.command.DomainCheck;
import kz.newt.eppclient.command.DomainCreate;
import kz.newt.eppclient.command.DomainDelete;
import kz.newt.eppclient.command.DomainInfo;
import kz.newt.eppclient.command.DomainRenew;
import kz.newt.eppclient.command.DomainTransfer;
import kz.newt.eppclient.command.DomainUpdate;
import kz.newt.eppclient.command.HostCheck;
import kz.newt.eppclient.command.HostCreate;
import kz.newt.eppclient.command.HostDelete;
import kz.newt.eppclient.command.HostInfo;
import kz.newt.eppclient.command.HostUpdate;
import kz.newt.eppclient.command.ContactCheck;
import kz.newt.eppclient.command.ContactTransfer;
import kz.newt.eppclient.command.AccountInfo;
import kz.newt.eppclient.command.PollAck;
import kz.newt.eppclient.command.DomainRestore;

import java.util.List;

/** Общедоступные модели, используемые предварительно скомпилированными XML-шаблонами JTE. */
public final class EppTemplateModels {
    private EppTemplateModels() {
    }

    public record Login(EppSettings settings, List<String> objectUris, List<String> extensionUris, String transactionId) {
        public Login {
            objectUris = List.copyOf(objectUris);
            extensionUris = List.copyOf(extensionUris);
        }
    }

    public record Hello() {
    }

    public record Logout(String transactionId) {
    }

    public record ContactCreate2025Command(kz.newt.eppclient.spec.v20250101.ContactCreate contact,
                                           String transactionId) {
    }

    public record ContactCreate2026Command(kz.newt.eppclient.spec.v20260601.ContactCreate contact,
                                           EppNamespaces namespaces,
                                           String transactionId) {
    }

    /** Базовая модель contact:update; версия 2026 ниже добавляет residenceDetails. */

    public record ContactUpdateCommand(ContactUpdate contact, String transactionId) {
    }

    public record ContactUpdate2026Command(kz.newt.eppclient.spec.v20260601.ContactUpdate contact,
                                           EppNamespaces namespaces,
                                           String transactionId) {
    }

    /** Запрос удаления одинаков во всех версиях, поэтому модель использует базовый тип. */
    public record ContactDeleteCommand(ContactDelete contact, String transactionId) {
    }

    /** Запрос info одинаков во всех версиях (различается только ответ сервера). */
    public record ContactInfoCommand(ContactInfo contact, String transactionId) {
    }
    public record ContactCheckCommand(ContactCheck contact, String transactionId) { }
    public record ContactTransferCommand(ContactTransfer contact, String transactionId) { }
    public record AccountInfoCommand(AccountInfo account, String namespaceUri, String transactionId) { }
    public record PollCommand(String transactionId) { }
    public record PollAckCommand(PollAck poll, String transactionId) { }
    public record DomainRestoreCommand(DomainRestore domain, EppNamespaces namespaces, String transactionId) { }

    public record DomainCheckCommand(DomainCheck domain, String transactionId) { }
    public record DomainCreateCommand(DomainCreate domain, EppNamespaces namespaces, String transactionId) { }
    public record DomainUpdateCommand(DomainUpdate domain, EppNamespaces namespaces, String transactionId) { }
    public record DomainUpdate2026Command(kz.newt.eppclient.spec.v20260601.DomainUpdate domain,
                                          EppNamespaces namespaces,
                                          String transactionId) { }
    public record DomainDeleteCommand(DomainDelete domain, String transactionId) { }
    public record DomainInfoCommand(DomainInfo domain, String transactionId) { }
    public record DomainRenewCommand(DomainRenew domain, String transactionId) { }
    public record DomainTransferCommand(DomainTransfer domain, String transactionId) { }

    public record HostCheckCommand(HostCheck host, String transactionId) { }
    public record HostCreateCommand(HostCreate host, String transactionId) { }
    public record HostUpdateCommand(HostUpdate host, String transactionId) { }
    public record HostDeleteCommand(HostDelete host, String transactionId) { }
    public record HostInfoCommand(HostInfo host, String transactionId) { }
}
