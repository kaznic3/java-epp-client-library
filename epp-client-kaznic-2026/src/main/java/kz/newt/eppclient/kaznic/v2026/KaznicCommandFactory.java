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

    /**
     * Starts a KazNIC account:info request for this profile.
     *
     * @return new account information builder
     */
    public AccountInfo.Builder accountInfo() {
        return new AccountInfo.Builder(profileId());
    }

    /**
     * Applies the KazNIC registry rules in place of the generic RFC contact-name rule.
     *
     * @param command command to check before encoding
     * @throws IllegalArgumentException with a readable reason when the registry would reject it
     */
    @Override
    public void validate(EppCommand<?> command) {
        KaznicValidation.validate(command);
    }

    /**
     * Lists the RFC operations plus account:info.
     *
     * @return immutable operation identifiers in object:verb form
     */
    @Override
    public Set<String> supportedOperations() {
        return operations;
    }

    /**
     * Identifies the profile bound to the commands of this factory.
     *
     * @return KazNIC profile identifier
     */
    @Override
    public ProfileId profileId() {
        return standard.profileId();
    }

    /**
     * Returns the KazNIC contact rules: residence details are allowed but not required, since only
     * the server knows whether a contact is a registrant.
     *
     * @return contact validation rules
     */
    @Override
    public ContactRules contactRules() {
        return standard.contactRules();
    }

    /**
     * Starts the standard {@code contactCreate} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public ContactCreate.Builder contactCreate() {
        return standard.contactCreate();
    }

    /**
     * Starts the standard {@code contactInfo} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public ContactInfo.Builder contactInfo() {
        return standard.contactInfo();
    }

    /**
     * Starts the standard {@code contactDelete} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public ContactDelete.Builder contactDelete() {
        return standard.contactDelete();
    }

    /**
     * Starts the standard {@code contactCheck} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public ContactCheck.Builder contactCheck() {
        return standard.contactCheck();
    }

    /**
     * Starts the standard {@code contactUpdate} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public ContactUpdate.Builder contactUpdate() {
        return standard.contactUpdate();
    }

    /**
     * Starts the standard {@code contactTransfer} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public ContactTransfer.Builder contactTransfer() {
        return standard.contactTransfer();
    }

    /**
     * Starts the standard {@code domainInfo} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public DomainInfo.Builder domainInfo() {
        return standard.domainInfo();
    }

    /**
     * Starts the standard {@code domainCheck} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public DomainCheck.Builder domainCheck() {
        return standard.domainCheck();
    }

    /**
     * Starts the standard {@code domainCreate} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public DomainCreate.Builder domainCreate() {
        return standard.domainCreate();
    }

    /**
     * Starts the standard {@code domainDelete} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public DomainDelete.Builder domainDelete() {
        return standard.domainDelete();
    }

    /**
     * Starts the standard {@code domainUpdate} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public DomainUpdate.Builder domainUpdate() {
        return standard.domainUpdate();
    }

    /**
     * Starts the standard {@code domainRenew} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public DomainRenew.Builder domainRenew() {
        return standard.domainRenew();
    }

    /**
     * Starts the standard {@code domainTransfer} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public DomainTransfer.Builder domainTransfer() {
        return standard.domainTransfer();
    }

    /**
     * Starts the standard {@code hostCheck} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public HostCheck.Builder hostCheck() {
        return standard.hostCheck();
    }

    /**
     * Starts the standard {@code hostInfo} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public HostInfo.Builder hostInfo() {
        return standard.hostInfo();
    }

    /**
     * Starts the standard {@code hostCreate} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public HostCreate.Builder hostCreate() {
        return standard.hostCreate();
    }

    /**
     * Starts the standard {@code hostDelete} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public HostDelete.Builder hostDelete() {
        return standard.hostDelete();
    }

    /**
     * Starts the standard {@code hostUpdate} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public HostUpdate.Builder hostUpdate() {
        return standard.hostUpdate();
    }

    /**
     * Starts the standard {@code poll} builder bound to this profile.
     *
     * @return new builder
     */
    @Override
    public Poll.Builder poll() {
        return standard.poll();
    }
}
