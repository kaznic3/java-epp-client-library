package kz.newt.eppclient.kaznic.v2026;

import java.util.HashSet;
import java.util.Set;
import kz.newt.eppclient.command.ContactCheck;
import kz.newt.eppclient.command.ContactCreate;
import kz.newt.eppclient.command.ContactDelete;
import kz.newt.eppclient.command.ContactInfo;
import kz.newt.eppclient.command.ContactRules;
import kz.newt.eppclient.command.ContactTransfer;
import kz.newt.eppclient.command.ContactUpdate;
import kz.newt.eppclient.command.DefaultEppCommandFactory;
import kz.newt.eppclient.command.DomainCheck;
import kz.newt.eppclient.command.DomainCreate;
import kz.newt.eppclient.command.DomainDelete;
import kz.newt.eppclient.command.DomainInfo;
import kz.newt.eppclient.command.DomainRenew;
import kz.newt.eppclient.command.DomainTransfer;
import kz.newt.eppclient.command.DomainUpdate;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.command.EppCommandFactory;
import kz.newt.eppclient.command.HostCheck;
import kz.newt.eppclient.command.HostCreate;
import kz.newt.eppclient.command.HostDelete;
import kz.newt.eppclient.command.HostInfo;
import kz.newt.eppclient.command.HostUpdate;
import kz.newt.eppclient.command.Poll;
import kz.newt.eppclient.profile.ProfileId;

/**
 * Command factory of the KazNIC profile: the standard RFC builders plus account:info, with the
 * registry policy of {@link KaznicValidation} in place of the generic RFC contact-name rule.
 */
public final class KaznicCommandFactory implements EppCommandFactory {
    private final DefaultEppCommandFactory standard;
    private final Set<String> operations;

    KaznicCommandFactory(ProfileId profileId, ContactRules rules) {
        standard = new DefaultEppCommandFactory(profileId, rules);
        Set<String> all = new HashSet<>(standard.supportedOperations());
        all.add("account:info");
        operations = Set.copyOf(all);
    }

    public AccountInfo.Builder accountInfo() {
        return new AccountInfo.Builder(profileId());
    }

    @Override
    public void validate(EppCommand<?> command) {
        KaznicValidation.validate(command);
    }

    @Override
    public Set<String> supportedOperations() {
        return operations;
    }

    @Override
    public ProfileId profileId() {
        return standard.profileId();
    }

    @Override
    public ContactRules contactRules() {
        return standard.contactRules();
    }

    @Override
    public ContactCreate.Builder contactCreate() {
        return standard.contactCreate();
    }

    @Override
    public ContactInfo.Builder contactInfo() {
        return standard.contactInfo();
    }

    @Override
    public ContactDelete.Builder contactDelete() {
        return standard.contactDelete();
    }

    @Override
    public ContactCheck.Builder contactCheck() {
        return standard.contactCheck();
    }

    @Override
    public ContactUpdate.Builder contactUpdate() {
        return standard.contactUpdate();
    }

    @Override
    public ContactTransfer.Builder contactTransfer() {
        return standard.contactTransfer();
    }

    @Override
    public DomainInfo.Builder domainInfo() {
        return standard.domainInfo();
    }

    @Override
    public DomainCheck.Builder domainCheck() {
        return standard.domainCheck();
    }

    @Override
    public DomainCreate.Builder domainCreate() {
        return standard.domainCreate();
    }

    @Override
    public DomainDelete.Builder domainDelete() {
        return standard.domainDelete();
    }

    @Override
    public DomainUpdate.Builder domainUpdate() {
        return standard.domainUpdate();
    }

    @Override
    public DomainRenew.Builder domainRenew() {
        return standard.domainRenew();
    }

    @Override
    public DomainTransfer.Builder domainTransfer() {
        return standard.domainTransfer();
    }

    @Override
    public HostCheck.Builder hostCheck() {
        return standard.hostCheck();
    }

    @Override
    public HostInfo.Builder hostInfo() {
        return standard.hostInfo();
    }

    @Override
    public HostCreate.Builder hostCreate() {
        return standard.hostCreate();
    }

    @Override
    public HostDelete.Builder hostDelete() {
        return standard.hostDelete();
    }

    @Override
    public HostUpdate.Builder hostUpdate() {
        return standard.hostUpdate();
    }

    @Override
    public Poll.Builder poll() {
        return standard.poll();
    }
}
