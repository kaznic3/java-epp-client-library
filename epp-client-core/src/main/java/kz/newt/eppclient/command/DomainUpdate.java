package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.copy;
import static kz.newt.eppclient.command.CommandValidation.optional;
import static kz.newt.eppclient.command.CommandValidation.profile;
import static kz.newt.eppclient.command.CommandValidation.required;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.EmptyResult;

/**
 * RFC 5731 domain:update. Only client statuses can be added or removed (see {@link StatusCodes}).
 * An update that carries only extension data (registry fields, secDNS, an RGP restore) is valid.
 *
 * @param profileId EPP profile used to validate and encode the command.
 * @param name Domain name to update.
 * @param addNameservers Host object nameservers to add.
 * @param removeNameservers Host object nameservers to remove.
 * @param addHostAttributes Host attributes and addresses to add.
 * @param removeHostAttributes Host attribute names to remove.
 * @param addContacts Contact references to add.
 * @param removeContacts Contact references to remove.
 * @param addStatuses Domain statuses to add.
 * @param removeStatuses Domain statuses to remove.
 * @param registrant Replacement registrant contact identifier, when supplied.
 * @param authInfo Replacement authorization information, when supplied.
 * @param extensions Profile-specific extensions included in the update.
 */
@EppOperation("domain:update")
public record DomainUpdate(
        ProfileId profileId,
        String name,
        List<String> addNameservers,
        List<String> removeNameservers,
        List<DomainHostAttribute> addHostAttributes,
        List<DomainHostAttribute> removeHostAttributes,
        List<ContactReference> addContacts,
        List<ContactReference> removeContacts,
        List<String> addStatuses,
        List<String> removeStatuses,
        String registrant,
        String authInfo,
        List<CommandExtension> extensions)
        implements EppCommand<EmptyResult> {
    /**
     * Normalizes names and optional strings and makes immutable collection copies. Each add or
     * remove set may use host objects or host attributes. Extension-only updates are accepted.
     *
     * @throws IllegalArgumentException if a value is invalid, a change set mixes nameserver
     *     representations, or the request contains no changes
     * @throws NullPointerException if the profile or a collection element is null
     */
    public DomainUpdate {
        profileId = profile(profileId);
        name = DomainNames.normalize(name, "domain name");
        addNameservers = hosts(addNameservers);
        removeNameservers = hosts(removeNameservers);
        addHostAttributes = copy(addHostAttributes);
        removeHostAttributes = copy(removeHostAttributes);
        if ((!addNameservers.isEmpty() && !addHostAttributes.isEmpty())
                || (!removeNameservers.isEmpty() && !removeHostAttributes.isEmpty()))
            throw new IllegalArgumentException(
                    "domain:ns uses hostObj or hostAttr within each change set");
        addContacts = copy(addContacts);
        removeContacts = copy(removeContacts);
        addStatuses = copy(addStatuses).stream().map(StatusCodes::domain).toList();
        removeStatuses = copy(removeStatuses).stream().map(StatusCodes::domain).toList();
        registrant = optional(registrant);
        if (!registrant.isEmpty())
            registrant = CommandValidation.clientIdentifier(registrant, "registrant");
        authInfo = optional(authInfo);
        extensions = CommandValidation.extensions(extensions);
        if (addNameservers.isEmpty()
                && removeNameservers.isEmpty()
                && addHostAttributes.isEmpty()
                && removeHostAttributes.isEmpty()
                && addContacts.isEmpty()
                && removeContacts.isEmpty()
                && addStatuses.isEmpty()
                && removeStatuses.isEmpty()
                && registrant.isBlank()
                && authInfo.isBlank()
                && extensions.isEmpty())
            throw new IllegalArgumentException("domain:update has no changes");
    }

    /**
     * Creates an update using host object nameservers without host attributes.
     *
     * @param profileId EPP profile used to validate and encode the command.
     * @param name Domain name to update.
     * @param addNameservers Host object nameservers to add.
     * @param removeNameservers Host object nameservers to remove.
     * @param addContacts Contact references to add.
     * @param removeContacts Contact references to remove.
     * @param addStatuses Domain statuses to add.
     * @param removeStatuses Domain statuses to remove.
     * @param registrant Replacement registrant contact identifier, when supplied.
     * @param authInfo Replacement authorization information, when supplied.
     * @throws IllegalArgumentException if values are invalid or no changes are supplied
     * @throws NullPointerException if the profile or a collection element is null
     */
    public DomainUpdate(
            ProfileId profileId,
            String name,
            List<String> addNameservers,
            List<String> removeNameservers,
            List<ContactReference> addContacts,
            List<ContactReference> removeContacts,
            List<String> addStatuses,
            List<String> removeStatuses,
            String registrant,
            String authInfo) {
        this(
                profileId,
                name,
                addNameservers,
                removeNameservers,
                List.of(),
                List.of(),
                addContacts,
                removeContacts,
                addStatuses,
                removeStatuses,
                registrant,
                authInfo,
                List.of());
    }

    /**
     * Creates an update using host object nameservers without host attributes.
     *
     * @param profileId EPP profile used to validate and encode the command.
     * @param name Domain name to update.
     * @param addNameservers Host object nameservers to add.
     * @param removeNameservers Host object nameservers to remove.
     * @param addContacts Contact references to add.
     * @param removeContacts Contact references to remove.
     * @param addStatuses Domain statuses to add.
     * @param removeStatuses Domain statuses to remove.
     * @param registrant Replacement registrant contact identifier, when supplied.
     * @param authInfo Replacement authorization information, when supplied.
     * @param extensions Profile-specific extensions included in the update.
     * @throws IllegalArgumentException if values are invalid or no changes are supplied
     * @throws NullPointerException if the profile or a collection element is null
     */
    public DomainUpdate(
            ProfileId profileId,
            String name,
            List<String> addNameservers,
            List<String> removeNameservers,
            List<ContactReference> addContacts,
            List<ContactReference> removeContacts,
            List<String> addStatuses,
            List<String> removeStatuses,
            String registrant,
            String authInfo,
            List<CommandExtension> extensions) {
        this(
                profileId,
                name,
                addNameservers,
                removeNameservers,
                List.of(),
                List.of(),
                addContacts,
                removeContacts,
                addStatuses,
                removeStatuses,
                registrant,
                authInfo,
                extensions);
    }

    private static List<String> hosts(List<String> values) {
        return copy(values).stream()
                .map(value -> DomainNames.normalize(value, "nameserver"))
                .toList();
    }

    @Override
    public String toString() {
        return "DomainUpdate[profileId=" + profileId + ", name=" + name + ", authInfo=***]";
    }

    /** Accumulates additions and removals; scalar setters replace previously supplied values. */
    public static final class Builder {
        private final ProfileId profileId;
        private String name, registrant, authInfo;
        private final List<String> addNameservers = new ArrayList<>(),
                removeNameservers = new ArrayList<>();
        private final List<DomainHostAttribute> addHostAttributes = new ArrayList<>(),
                removeHostAttributes = new ArrayList<>();
        private final List<ContactReference> addContacts = new ArrayList<>(),
                removeContacts = new ArrayList<>();
        private final List<String> addStatuses = new ArrayList<>(),
                removeStatuses = new ArrayList<>();
        private final List<CommandExtension> extensions = new ArrayList<>();

        /**
         * Starts an update bound to one profile.
         *
         * @param profileId non-null profile used to encode the command
         * @throws NullPointerException if profileId is null
         */
        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        /**
         * Sets the domain to update.
         *
         * @param value Unicode or ASCII domain name
         * @return this builder
         */
        public Builder name(String value) {
            name = value;
            return this;
        }

        /**
         * Appends a host object nameserver to add.
         *
         * @param value nonblank nameserver name
         * @return this builder
         */
        public Builder addNameserver(String value) {
            addNameservers.add(required(value, "nameserver"));
            return this;
        }

        /**
         * Appends a host object nameserver to remove.
         *
         * @param value nonblank nameserver name
         * @return this builder
         */
        public Builder removeNameserver(String value) {
            removeNameservers.add(required(value, "nameserver"));
            return this;
        }

        /**
         * Appends host attributes to add; the add set cannot also contain host objects.
         *
         * @param value non-null nameserver attributes
         * @return this builder
         */
        public Builder addHostAttribute(DomainHostAttribute value) {
            addHostAttributes.add(java.util.Objects.requireNonNull(value, "hostAttribute"));
            return this;
        }

        /**
         * Appends host attributes to remove; the remove set cannot also contain host objects.
         *
         * @param value non-null nameserver attributes
         * @return this builder
         */
        public Builder removeHostAttribute(DomainHostAttribute value) {
            removeHostAttributes.add(java.util.Objects.requireNonNull(value, "hostAttribute"));
            return this;
        }

        /**
         * Appends a contact reference to the add set.
         *
         * @param type admin, billing or tech role
         * @param id contact identifier
         * @return this builder
         * @throws IllegalArgumentException if the role or identifier is invalid
         */
        public Builder addContact(String type, String id) {
            addContacts.add(new ContactReference(type, id));
            return this;
        }

        /**
         * Appends a contact reference to the remove set.
         *
         * @param type admin, billing or tech role
         * @param id contact identifier
         * @return this builder
         * @throws IllegalArgumentException if the role or identifier is invalid
         */
        public Builder removeContact(String type, String id) {
            removeContacts.add(new ContactReference(type, id));
            return this;
        }

        /**
         * Appends a client-settable domain status to add.
         *
         * @param value domain status accepted by StatusCodes.domain
         * @return this builder
         */
        public Builder addStatus(String value) {
            addStatuses.add(StatusCodes.domain(value));
            return this;
        }

        /**
         * Appends a client-settable domain status to remove.
         *
         * @param value domain status accepted by StatusCodes.domain
         * @return this builder
         */
        public Builder removeStatus(String value) {
            removeStatuses.add(StatusCodes.domain(value));
            return this;
        }

        /**
         * Sets a replacement registrant; blank input leaves it unchanged.
         *
         * @param value contact identifier, or null/blank to omit the change
         * @return this builder
         */
        public Builder registrant(String value) {
            registrant = value;
            return this;
        }

        /**
         * Sets replacement authorization information; blank input leaves it unchanged.
         *
         * @param value authorization value, or null/blank to omit the change
         * @return this builder
         */
        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        /**
         * Appends a profile extension; an extension alone constitutes a change.
         *
         * @param value non-null command extension
         * @return this builder
         */
        public Builder extension(CommandExtension value) {
            extensions.add(java.util.Objects.requireNonNull(value, "extension"));
            return this;
        }

        /**
         * Creates an immutable update after validating the accumulated changes.
         *
         * @return update with independent collection snapshots
         * @throws IllegalArgumentException if values are invalid, nameserver representations are
         *     mixed within a change set, or no changes were supplied
         */
        public DomainUpdate build() {
            return new DomainUpdate(
                    profileId,
                    name,
                    addNameservers,
                    removeNameservers,
                    addHostAttributes,
                    removeHostAttributes,
                    addContacts,
                    removeContacts,
                    addStatuses,
                    removeStatuses,
                    registrant,
                    authInfo,
                    extensions);
        }
    }
}
