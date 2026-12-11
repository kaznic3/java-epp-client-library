package kz.kaznic.eppclient.command;

import java.util.Set;
import kz.kaznic.eppclient.profile.Profile;

/** Minimal abstract factory bound to one profile. */
public interface EppCommandFactory {
    /**
     * Returns the profile bound to commands produced by this factory.
     *
     * @return profile bound to the commands
     */
    Profile profile();

    /**
     * Supplies profile-specific contact input constraints.
     *
     * @return contact validation rules
     */
    ContactRules contactRules();

    /**
     * Starts a ContactCreate command for this factory's profile.
     *
     * @return a new command builder
     */
    ContactCreate.Builder contactCreate();

    /**
     * Starts a ContactInfo command for this factory's profile.
     *
     * @return a new command builder
     */
    ContactInfo.Builder contactInfo();

    /**
     * Starts a ContactDelete command for this factory's profile.
     *
     * @return a new command builder
     */
    ContactDelete.Builder contactDelete();

    /**
     * Starts a ContactCheck command for this factory's profile.
     *
     * @return a new command builder
     * @throws UnsupportedOperationException if the provider does not implement this operation
     */
    default ContactCheck.Builder contactCheck() {
        throw unsupported("contact:check");
    }

    /**
     * Starts a DomainInfo command for this factory's profile.
     *
     * @return a new command builder
     * @throws UnsupportedOperationException if the provider does not implement this operation
     */
    default DomainInfo.Builder domainInfo() {
        throw unsupported("domain:info");
    }

    /**
     * Lists operation identifiers advertised by this factory. The default keeps compatibility with
     * providers implementing only the original contact operations.
     *
     * @return supported identifiers in object:verb form, including session:poll when supported
     */
    default Set<String> supportedOperations() {
        return Set.of("contact:create", "contact:info", "contact:delete");
    }

    /**
     * Profile policy applied by the client to every command before it is encoded: registry rules
     * that go beyond the RFC syntax enforced by the command classes themselves.
     *
     * @param command command to validate before encoding
     * @throws IllegalArgumentException with a user-readable reason when the command is rejected
     */
    default void validate(EppCommand<?> command) {}

    /**
     * Starts a DomainCheck command for this factory's profile.
     *
     * @return a new command builder
     * @throws UnsupportedOperationException if the provider does not implement this operation
     */
    default DomainCheck.Builder domainCheck() {
        throw unsupported("domain:check");
    }

    /**
     * Starts a DomainCreate command for this factory's profile.
     *
     * @return a new command builder
     * @throws UnsupportedOperationException if the provider does not implement this operation
     */
    default DomainCreate.Builder domainCreate() {
        throw unsupported("domain:create");
    }

    /**
     * Starts a DomainDelete command for this factory's profile.
     *
     * @return a new command builder
     * @throws UnsupportedOperationException if the provider does not implement this operation
     */
    default DomainDelete.Builder domainDelete() {
        throw unsupported("domain:delete");
    }

    /**
     * Starts a DomainUpdate command for this factory's profile.
     *
     * @return a new command builder
     * @throws UnsupportedOperationException if the provider does not implement this operation
     */
    default DomainUpdate.Builder domainUpdate() {
        throw unsupported("domain:update");
    }

    /**
     * Starts a DomainRenew command for this factory's profile.
     *
     * @return a new command builder
     * @throws UnsupportedOperationException if the provider does not implement this operation
     */
    default DomainRenew.Builder domainRenew() {
        throw unsupported("domain:renew");
    }

    /**
     * Starts a DomainTransfer command for this factory's profile.
     *
     * @return a new command builder
     * @throws UnsupportedOperationException if the provider does not implement this operation
     */
    default DomainTransfer.Builder domainTransfer() {
        throw unsupported("domain:transfer");
    }

    /**
     * Starts a HostCheck command for this factory's profile.
     *
     * @return a new command builder
     * @throws UnsupportedOperationException if the provider does not implement this operation
     */
    default HostCheck.Builder hostCheck() {
        throw unsupported("host:check");
    }

    /**
     * Starts a HostInfo command for this factory's profile.
     *
     * @return a new command builder
     * @throws UnsupportedOperationException if the provider does not implement this operation
     */
    default HostInfo.Builder hostInfo() {
        throw unsupported("host:info");
    }

    /**
     * Starts a HostCreate command for this factory's profile.
     *
     * @return a new command builder
     * @throws UnsupportedOperationException if the provider does not implement this operation
     */
    default HostCreate.Builder hostCreate() {
        throw unsupported("host:create");
    }

    /**
     * Starts a HostDelete command for this factory's profile.
     *
     * @return a new command builder
     * @throws UnsupportedOperationException if the provider does not implement this operation
     */
    default HostDelete.Builder hostDelete() {
        throw unsupported("host:delete");
    }

    /**
     * Starts a HostUpdate command for this factory's profile.
     *
     * @return a new command builder
     * @throws UnsupportedOperationException if the provider does not implement this operation
     */
    default HostUpdate.Builder hostUpdate() {
        throw unsupported("host:update");
    }

    /**
     * Starts a ContactUpdate command for this factory's profile.
     *
     * @return a new command builder
     * @throws UnsupportedOperationException if the provider does not implement this operation
     */
    default ContactUpdate.Builder contactUpdate() {
        throw unsupported("contact:update");
    }

    /**
     * Starts a ContactTransfer command for this factory's profile.
     *
     * @return a new command builder
     * @throws UnsupportedOperationException if the provider does not implement this operation
     */
    default ContactTransfer.Builder contactTransfer() {
        throw unsupported("contact:transfer");
    }

    /**
     * Starts a Poll command for this factory's profile.
     *
     * @return a new command builder
     * @throws UnsupportedOperationException if the provider does not implement this operation
     */
    default Poll.Builder poll() {
        throw unsupported("session:poll");
    }

    private UnsupportedOperationException unsupported(String operation) {
        return new UnsupportedOperationException(
                "Profile " + profile().version() + " does not support " + operation);
    }
}
