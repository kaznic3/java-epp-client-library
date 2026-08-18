package kz.newt.eppclient.spec.v20260601;

import kz.newt.eppclient.EppCommandFactory;
import kz.newt.eppclient.EppSpecification;

/**
 * Фабрика команд для спецификации KazNIC, датированной 2026-06-01. Ее builder для contact:create
 * дополнительно принимает данные о месте жительства из расширения contact-ext 1.0.
 */
public final class KazNicCommandFactory implements EppCommandFactory {
    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2026_06_01;
    }

    @Override
    public ContactCreate.Builder contactCreate() {
        return new ContactCreate.Builder();
    }

    @Override
    public ContactUpdate.Builder contactUpdate() {
        return new ContactUpdate.Builder();
    }

    @Override
    public ContactDelete.Builder contactDelete() {
        return new ContactDelete.Builder();
    }

    @Override
    public ContactInfo.Builder contactInfo() {
        return new ContactInfo.Builder();
    }

    @Override
    public DomainCheck.Builder domainCheck() {
        return new DomainCheck.Builder();
    }

    @Override
    public DomainCreate.Builder domainCreate() {
        return new DomainCreate.Builder();
    }

    @Override
    public DomainUpdate.Builder domainUpdate() {
        return new DomainUpdate.Builder();
    }

    @Override
    public DomainDelete.Builder domainDelete() {
        return new DomainDelete.Builder();
    }

    @Override
    public DomainInfo.Builder domainInfo() {
        return new DomainInfo.Builder();
    }

    @Override
    public DomainRenew.Builder domainRenew() {
        return new DomainRenew.Builder();
    }

    @Override
    public DomainTransfer.Builder domainTransfer() {
        return new DomainTransfer.Builder();
    }

    @Override
    public HostCheck.Builder hostCheck() {
        return new HostCheck.Builder();
    }

    @Override
    public HostCreate.Builder hostCreate() {
        return new HostCreate.Builder();
    }

    @Override
    public HostUpdate.Builder hostUpdate() {
        return new HostUpdate.Builder();
    }

    @Override
    public HostDelete.Builder hostDelete() {
        return new HostDelete.Builder();
    }

    @Override
    public HostInfo.Builder hostInfo() {
        return new HostInfo.Builder();
    }
}
