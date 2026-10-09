package kz.newt.eppclient.command;

import java.util.Set;
import kz.newt.eppclient.profile.ProfileId;

/** Minimal abstract factory bound to one profile. */
public interface EppCommandFactory {
    ProfileId profileId();

    ContactRules contactRules();

    ContactCreate.Builder contactCreate();

    ContactInfo.Builder contactInfo();

    ContactDelete.Builder contactDelete();

    /** Batch contact check; providers may opt in by implementing it. */
    default ContactCheck.Builder contactCheck() {
        throw unsupported("contact:check");
    }

    /** Existing domain-info model includes profile-specific response extensions. */
    default DomainInfo.Builder domainInfo() {
        throw unsupported("domain:info");
    }

    /** Older third-party factories continue to expose only their original contact operations. */
    default Set<String> supportedOperations() {
        return Set.of("contact:create", "contact:info", "contact:delete");
    }

    /**
     * Profile policy applied by the client to every command before it is encoded: registry rules
     * that go beyond the RFC syntax enforced by the command classes themselves.
     *
     * @throws IllegalArgumentException with a user-readable reason when the command is rejected
     */
    default void validate(EppCommand<?> command) {}

    default DomainCheck.Builder domainCheck() {
        throw unsupported("domain:check");
    }

    default DomainCreate.Builder domainCreate() {
        throw unsupported("domain:create");
    }

    default DomainDelete.Builder domainDelete() {
        throw unsupported("domain:delete");
    }

    default DomainUpdate.Builder domainUpdate() {
        throw unsupported("domain:update");
    }

    default DomainRenew.Builder domainRenew() {
        throw unsupported("domain:renew");
    }

    default DomainTransfer.Builder domainTransfer() {
        throw unsupported("domain:transfer");
    }

    default HostCheck.Builder hostCheck() {
        throw unsupported("host:check");
    }

    default HostInfo.Builder hostInfo() {
        throw unsupported("host:info");
    }

    default HostCreate.Builder hostCreate() {
        throw unsupported("host:create");
    }

    default HostDelete.Builder hostDelete() {
        throw unsupported("host:delete");
    }

    default HostUpdate.Builder hostUpdate() {
        throw unsupported("host:update");
    }

    default ContactUpdate.Builder contactUpdate() {
        throw unsupported("contact:update");
    }

    default ContactTransfer.Builder contactTransfer() {
        throw unsupported("contact:transfer");
    }

    default Poll.Builder poll() {
        throw unsupported("session:poll");
    }

    private UnsupportedOperationException unsupported(String operation) {
        return new UnsupportedOperationException(profileId() + " does not support " + operation);
    }
}
