package kz.newt.eppclient.command;

import java.util.Set;
import kz.newt.eppclient.profile.ProfileId;

/** Shared factory implementation; profiles provide only their validation policy. */
public final class DefaultEppCommandFactory implements EppCommandFactory {
    private final ProfileId profileId;
    private final ContactRules rules;

    /**
     * Creates the standard RFC command factory bound to a profile and its contact rules.
     *
     * @param profileId non-null profile identifier assigned to every command
     * @param rules non-null contact constraints used by contact creation builders
     * @throws NullPointerException if either argument is null
     */
    public DefaultEppCommandFactory(ProfileId profileId, ContactRules rules) {
        this.profileId = java.util.Objects.requireNonNull(profileId, "profileId");
        this.rules = java.util.Objects.requireNonNull(rules, "rules");
    }

    @Override
    public ProfileId profileId() {
        return profileId;
    }

    @Override
    public ContactRules contactRules() {
        return rules;
    }

    @Override
    public ContactCheck.Builder contactCheck() {
        return new ContactCheck.Builder(profileId);
    }

    @Override
    public ContactCreate.Builder contactCreate() {
        return new ContactCreate.Builder(profileId, rules);
    }

    @Override
    public ContactInfo.Builder contactInfo() {
        return new ContactInfo.Builder(profileId);
    }

    @Override
    public ContactDelete.Builder contactDelete() {
        return new ContactDelete.Builder(profileId);
    }

    private static final Set<String> OPERATIONS =
            Set.of(
                    "contact:create",
                    "contact:info",
                    "contact:delete",
                    "contact:check",
                    "contact:update",
                    "contact:transfer",
                    "domain:check",
                    "domain:info",
                    "domain:create",
                    "domain:delete",
                    "domain:update",
                    "domain:renew",
                    "domain:transfer",
                    "host:check",
                    "host:info",
                    "host:create",
                    "host:delete",
                    "host:update",
                    "session:poll");

    @Override
    public Set<String> supportedOperations() {
        return OPERATIONS;
    }

    /** RFC 5733 2.4: every postalInfo carries a personal or role name. */
    @Override
    public void validate(EppCommand<?> command) {
        if (command instanceof ContactCreate create && create.name().isEmpty())
            throw new IllegalArgumentException("contact name is required (RFC 5733 postalInfo)");
    }

    @Override
    public DomainInfo.Builder domainInfo() {
        return new DomainInfo.Builder(profileId);
    }

    @Override
    public DomainCheck.Builder domainCheck() {
        return new DomainCheck.Builder(profileId);
    }

    @Override
    public DomainCreate.Builder domainCreate() {
        return new DomainCreate.Builder(profileId);
    }

    @Override
    public DomainDelete.Builder domainDelete() {
        return new DomainDelete.Builder(profileId);
    }

    @Override
    public DomainUpdate.Builder domainUpdate() {
        return new DomainUpdate.Builder(profileId);
    }

    @Override
    public DomainRenew.Builder domainRenew() {
        return new DomainRenew.Builder(profileId);
    }

    @Override
    public DomainTransfer.Builder domainTransfer() {
        return new DomainTransfer.Builder(profileId);
    }

    @Override
    public HostCheck.Builder hostCheck() {
        return new HostCheck.Builder(profileId);
    }

    @Override
    public HostInfo.Builder hostInfo() {
        return new HostInfo.Builder(profileId);
    }

    @Override
    public HostCreate.Builder hostCreate() {
        return new HostCreate.Builder(profileId);
    }

    @Override
    public HostDelete.Builder hostDelete() {
        return new HostDelete.Builder(profileId);
    }

    @Override
    public HostUpdate.Builder hostUpdate() {
        return new HostUpdate.Builder(profileId);
    }

    @Override
    public ContactUpdate.Builder contactUpdate() {
        return new ContactUpdate.Builder(profileId);
    }

    @Override
    public ContactTransfer.Builder contactTransfer() {
        return new ContactTransfer.Builder(profileId);
    }

    @Override
    public Poll.Builder poll() {
        return new Poll.Builder(profileId);
    }
}
