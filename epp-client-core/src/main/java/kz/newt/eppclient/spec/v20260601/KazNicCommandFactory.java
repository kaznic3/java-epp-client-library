package kz.newt.eppclient.spec.v20260601;

import kz.newt.eppclient.EppCommandFactory;
import kz.newt.eppclient.EppSpecification;

/**
 * Фабрика команд для спецификации KazNIC, датированной 2026-06-01. Единственное место, где эта
 * константа записана: остальные команды получают её через builder.
 *
 * <p>Переопределены только те команды, у которых профиль добавляет свои поля: contact:create и
 * contact:update принимают residenceDetails из contact-ext 1.0, domain:update — CMS-подписи из
 * kz-law-ext 2.0.
 */
public final class KazNicCommandFactory implements EppCommandFactory {
    @Override
    public EppSpecification specification() {
        return EppSpecification.KAZNIC_2026_06_01;
    }

    @Override
    public ContactCreate.Builder contactCreate() {
        return new ContactCreate.Builder(specification());
    }

    @Override
    public ContactUpdate.Builder contactUpdate() {
        return new ContactUpdate.Builder(specification());
    }

    @Override
    public DomainUpdate.Builder domainUpdate() {
        return new DomainUpdate.Builder(specification());
    }
}
