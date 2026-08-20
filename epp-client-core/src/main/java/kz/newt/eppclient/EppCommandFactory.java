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
 * Создаёт builders, привязанные к конкретной версии спецификации EPP. Версия попадает в команду
 * через builder — единственная константа спецификации живёт в {@link #specification()}.
 *
 * <p>Абстрактными остаются только те команды, у которых профиль добавляет собственные поля:
 * реализация сужает возвращаемый тип до своего builder-а, и профильные методы становятся доступны
 * без приведения типов. Все остальные команды одинаковы для любого профиля и собраны в default.
 */
public interface EppCommandFactory {
    EppSpecification specification();

    ContactCreate.Builder<?> contactCreate();

    ContactUpdate.Builder<?> contactUpdate();

    DomainUpdate.Builder<?> domainUpdate();

    default ContactDelete.Builder contactDelete() {
        return new ContactDelete.Builder(specification());
    }

    default ContactInfo.Builder contactInfo() {
        return new ContactInfo.Builder(specification());
    }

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

    default DomainCheck.Builder domainCheck() {
        return new DomainCheck.Builder(specification());
    }

    default DomainCreate.Builder domainCreate() {
        return new DomainCreate.Builder(specification());
    }

    default DomainDelete.Builder domainDelete() {
        return new DomainDelete.Builder(specification());
    }

    default DomainInfo.Builder domainInfo() {
        return new DomainInfo.Builder(specification());
    }

    default DomainRenew.Builder domainRenew() {
        return new DomainRenew.Builder(specification());
    }

    default DomainTransfer.Builder domainTransfer() {
        return new DomainTransfer.Builder(specification());
    }

    default HostCheck.Builder hostCheck() {
        return new HostCheck.Builder(specification());
    }

    default HostCreate.Builder hostCreate() {
        return new HostCreate.Builder(specification());
    }

    default HostUpdate.Builder hostUpdate() {
        return new HostUpdate.Builder(specification());
    }

    default HostDelete.Builder hostDelete() {
        return new HostDelete.Builder(specification());
    }

    default HostInfo.Builder hostInfo() {
        return new HostInfo.Builder(specification());
    }
}
