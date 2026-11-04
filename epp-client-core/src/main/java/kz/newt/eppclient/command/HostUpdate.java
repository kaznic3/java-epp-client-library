package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.copy;
import static kz.newt.eppclient.command.CommandValidation.optional;
import static kz.newt.eppclient.command.CommandValidation.profile;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.EmptyResult;

/**
 * RFC 5732 host:update: adds or removes addresses and client statuses, or renames the host. At
 * least one change is required.
 *
 * @param profileId EPP profile used to validate and encode the command
 * @param name current host name
 * @param addAddresses addresses to add
 * @param removeAddresses addresses to remove
 * @param addStatuses client status codes to set, such as {@code clientDeleteProhibited}
 * @param removeStatuses client status codes to clear
 * @param newName new host name; empty to keep the current one
 */
@EppOperation("host:update")
public record HostUpdate(
        ProfileId profileId,
        String name,
        List<HostAddress> addAddresses,
        List<HostAddress> removeAddresses,
        List<String> addStatuses,
        List<String> removeStatuses,
        String newName)
        implements EppCommand<EmptyResult> {
    public HostUpdate {
        profileId = profile(profileId);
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

    public static final class Builder {
        private final ProfileId profileId;
        private String name, newName;
        private final List<HostAddress> addAddresses = new ArrayList<>(),
                removeAddresses = new ArrayList<>();
        private final List<String> addStatuses = new ArrayList<>(),
                removeStatuses = new ArrayList<>();

        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public Builder addAddress(String value, String version) {
            addAddresses.add(new HostAddress(value, version));
            return this;
        }

        public Builder removeAddress(String value, String version) {
            removeAddresses.add(new HostAddress(value, version));
            return this;
        }

        public Builder addStatus(String value) {
            addStatuses.add(StatusCodes.host(value));
            return this;
        }

        public Builder removeStatus(String value) {
            removeStatuses.add(StatusCodes.host(value));
            return this;
        }

        public Builder newName(String value) {
            newName = value;
            return this;
        }

        public HostUpdate build() {
            return new HostUpdate(
                    profileId,
                    name,
                    addAddresses,
                    removeAddresses,
                    addStatuses,
                    removeStatuses,
                    newName);
        }
    }
}
