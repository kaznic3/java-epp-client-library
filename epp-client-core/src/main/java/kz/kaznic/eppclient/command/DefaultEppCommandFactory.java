package kz.kaznic.eppclient.command;

import java.util.Set;
import kz.kaznic.eppclient.profile.Profile;

/** Shared factory implementation; profiles provide only their validation policy. */
public final class DefaultEppCommandFactory implements EppCommandFactory {
    private final Profile profile;
    private final ContactRules rules;

    /**
     * Creates the standard RFC command factory bound to a profile and its contact rules.
     *
     * @param profile non-null profile assigned to every command
     * @param rules non-null contact constraints used by contact creation builders
     * @throws NullPointerException if either argument is null
     */
    public DefaultEppCommandFactory(Profile profile, ContactRules rules) {
        this.profile = java.util.Objects.requireNonNull(profile, "profile");
        this.rules = java.util.Objects.requireNonNull(rules, "rules");
    }

    @Override
    public Profile profile() {
        return profile;
    }

    @Override
    public ContactRules contactRules() {
        return rules;
    }

    @Override
    public ContactCheck.Builder contactCheck() {
        return new ContactCheck.Builder(profile);
    }

    @Override
    public ContactCreate.Builder contactCreate() {
        return new ContactCreate.Builder(profile, rules);
    }

    @Override
    public ContactInfo.Builder contactInfo() {
        return new ContactInfo.Builder(profile);
    }

    @Override
    public ContactDelete.Builder contactDelete() {
        return new ContactDelete.Builder(profile);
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
        return new DomainInfo.Builder(profile);
    }

    @Override
    public DomainCheck.Builder domainCheck() {
        return new DomainCheck.Builder(profile);
    }

    @Override
    public DomainCreate.Builder domainCreate() {
        return new DomainCreate.Builder(profile);
    }

    @Override
    public DomainDelete.Builder domainDelete() {
        return new DomainDelete.Builder(profile);
    }

    @Override
    public DomainUpdate.Builder domainUpdate() {
        return new DomainUpdate.Builder(profile);
    }

    @Override
    public DomainRenew.Builder domainRenew() {
        return new DomainRenew.Builder(profile);
    }

    @Override
    public DomainTransfer.Builder domainTransfer() {
        return new DomainTransfer.Builder(profile);
    }

    @Override
    public HostCheck.Builder hostCheck() {
        return new HostCheck.Builder(profile);
    }

    @Override
    public HostInfo.Builder hostInfo() {
        return new HostInfo.Builder(profile);
    }

    @Override
    public HostCreate.Builder hostCreate() {
        return new HostCreate.Builder(profile);
    }

    @Override
    public HostDelete.Builder hostDelete() {
        return new HostDelete.Builder(profile);
    }

    @Override
    public HostUpdate.Builder hostUpdate() {
        return new HostUpdate.Builder(profile);
    }

    @Override
    public ContactUpdate.Builder contactUpdate() {
        return new ContactUpdate.Builder(profile);
    }

    @Override
    public ContactTransfer.Builder contactTransfer() {
        return new ContactTransfer.Builder(profile);
    }

    @Override
    public Poll.Builder poll() {
        return new Poll.Builder(profile);
    }
}
