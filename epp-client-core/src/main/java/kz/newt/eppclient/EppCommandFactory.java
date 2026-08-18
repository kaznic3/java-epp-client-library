package kz.newt.eppclient;

import kz.newt.eppclient.command.AccountInfo;
import kz.newt.eppclient.command.ContactCheck;
import kz.newt.eppclient.command.ContactCreate;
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
import kz.newt.eppclient.command.HostCheck;
import kz.newt.eppclient.command.HostCreate;
import kz.newt.eppclient.command.HostDelete;
import kz.newt.eppclient.command.HostInfo;
import kz.newt.eppclient.command.HostUpdate;
import kz.newt.eppclient.command.PollAck;
import kz.newt.eppclient.command.PollRequest;

/**
 * Создаёт builders, привязанные к конкретной версии спецификации EPP. Классы-реализации сужают
 * возвращаемые типы до своих builders, поэтому поля, специфичные для конкретной версии, доступны
 * только через соответствующую фабрику.
 */
public interface EppCommandFactory {
    EppSpecification specification();

    ContactCreate.Builder<?> contactCreate();

    ContactUpdate.Builder<?> contactUpdate();

    ContactDelete.Builder<?> contactDelete();

    ContactInfo.Builder<?> contactInfo();

    default ContactCheck.Builder contactCheck() {
        return new ContactCheck.Builder(specification());
    }

    default ContactTransfer.Builder contactTransfer() {
        return new ContactTransfer.Builder(specification());
    }

    default AccountInfo.Builder accountInfo() {
        return new AccountInfo.Builder(specification());
    }

    default PollRequest pollRequest() {
        return new PollRequest(specification());
    }

    default PollAck pollAck(String messageId) {
        return new PollAck(specification(), messageId);
    }

    default DomainRestore.Builder domainRestoreRequest() {
        return new DomainRestore.Builder(specification(), DomainRestore.Operation.REQUEST);
    }

    default DomainRestore.Builder domainRestoreReport() {
        return new DomainRestore.Builder(specification(), DomainRestore.Operation.REPORT);
    }

    DomainCheck.Builder<?> domainCheck();

    DomainCreate.Builder<?> domainCreate();

    DomainUpdate.Builder<?> domainUpdate();

    DomainDelete.Builder<?> domainDelete();

    DomainInfo.Builder<?> domainInfo();

    DomainRenew.Builder<?> domainRenew();

    DomainTransfer.Builder<?> domainTransfer();

    HostCheck.Builder<?> hostCheck();

    HostCreate.Builder<?> hostCreate();

    HostUpdate.Builder<?> hostUpdate();

    HostDelete.Builder<?> hostDelete();

    HostInfo.Builder<?> hostInfo();
}
