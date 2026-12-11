package kz.kaznic.eppclient.command;

import static kz.kaznic.eppclient.command.CommandValidation.copy;
import static kz.kaznic.eppclient.command.CommandValidation.optional;
import static kz.kaznic.eppclient.command.CommandValidation.requireProfile;

import java.util.ArrayList;
import java.util.List;
import kz.kaznic.eppclient.profile.Profile;
import kz.kaznic.eppclient.response.EmptyResult;

/**
 * RFC 5732 host:update: adds or removes addresses and client statuses, or renames the host. At
 * least one change is required.
 *
 * @param profile EPP profile used to validate and encode the command
 * @param name current host name
 * @param addAddresses addresses to add
 * @param removeAddresses addresses to remove
 * @param addStatuses client status codes to set, such as {@code clientDeleteProhibited}
 * @param removeStatuses client status codes to clear
 * @param newName new host name; empty to keep the current one
 */
@EppOperation("host:update")
public record HostUpdate(
        Profile profile,
        String name,
        List<HostAddress> addAddresses,
        List<HostAddress> removeAddresses,
        List<String> addStatuses,
        List<String> removeStatuses,
        String newName)
        implements EppCommand<EmptyResult> {
    /**
     * Normalizes names and statuses and copies the lists. A blank new name keeps the host name.
     *
     * @throws IllegalArgumentException if a name or status is invalid, or no change is supplied
     * @throws NullPointerException if the profile or a list element is null
     */
    public HostUpdate {
        profile = requireProfile(profile);
        name = DomainNames.normalize(name, "host name");
        addAddresses = copy(addAddresses);
        removeAddresses = copy(removeAddresses);
        addStatuses = copy(addStatuses).stream().map(StatusCodes::host).toList();
        removeStatuses = copy(removeStatuses).stream().map(StatusCodes::host).toList();
        newName =
                optional(newName).isEmpty() ? "" : DomainNames.normalize(newName, "new host name");
        if (addAddresses.isEmpty()
                && removeAddresses.isEmpty()
                && addStatuses.isEmpty()
                && removeStatuses.isEmpty()
                && newName.isBlank())
            throw new IllegalArgumentException("host:update has no changes");
    }

    /** Accumulates host changes; the last newName call determines the replacement name. */
    public static final class Builder {
        private final Profile profile;
        private String name, newName;
        private final List<HostAddress> addAddresses = new ArrayList<>(),
                removeAddresses = new ArrayList<>();
        private final List<String> addStatuses = new ArrayList<>(),
                removeStatuses = new ArrayList<>();

        /**
         * Starts an update for a profile.
         *
         * @param profile non-null profile used to encode the command
         * @throws NullPointerException if profile is null
         */
        public Builder(Profile profile) {
            this.profile = requireProfile(profile);
        }

        /**
         * Selects the host to update.
         *
         * @param value current Unicode or ASCII host name
         * @return this builder
         */
        public Builder name(String value) {
            name = value;
            return this;
        }

        /**
         * Appends an IP address to add.
         *
         * @param value address literal of the given family
         * @param version v4 or v6
         * @return this builder
         * @throws IllegalArgumentException if the address does not match its family
         */
        public Builder addAddress(String value, String version) {
            addAddresses.add(new HostAddress(value, version));
            return this;
        }

        /**
         * Appends an IP address to remove.
         *
         * @param value address literal of the given family
         * @param version v4 or v6
         * @return this builder
         * @throws IllegalArgumentException if the address does not match its family
         */
        public Builder removeAddress(String value, String version) {
            removeAddresses.add(new HostAddress(value, version));
            return this;
        }

        /**
         * Appends a client-settable host status to add.
         *
         * @param value clientDeleteProhibited or clientUpdateProhibited
         * @return this builder
         * @throws IllegalArgumentException if the status is not client-settable
         */
        public Builder addStatus(String value) {
            addStatuses.add(StatusCodes.host(value));
            return this;
        }

        /**
         * Appends a client-settable host status to remove.
         *
         * @param value clientDeleteProhibited or clientUpdateProhibited
         * @return this builder
         * @throws IllegalArgumentException if the status is not client-settable
         */
        public Builder removeStatus(String value) {
            removeStatuses.add(StatusCodes.host(value));
            return this;
        }

        /**
         * Renames the host.
         *
         * @param value new Unicode or ASCII host name, or null/blank to keep the current name
         * @return this builder
         */
        public Builder newName(String value) {
            newName = value;
            return this;
        }

        /**
         * Creates the validated update.
         *
         * @return immutable host:update command
         * @throws IllegalArgumentException if a value is invalid or the update has no changes
         */
        public HostUpdate build() {
            return new HostUpdate(
                    profile,
                    name,
                    addAddresses,
                    removeAddresses,
                    addStatuses,
                    removeStatuses,
                    newName);
        }
    }
}
