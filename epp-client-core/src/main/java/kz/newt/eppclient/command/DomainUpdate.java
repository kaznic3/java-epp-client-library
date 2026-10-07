package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.copy;
import static kz.newt.eppclient.command.CommandValidation.optional;
import static kz.newt.eppclient.command.CommandValidation.profile;
import static kz.newt.eppclient.command.CommandValidation.required;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.EmptyResult;

@EppOperation("domain:update")
public record DomainUpdate(
        ProfileId profileId,
        String name,
        List<String> addNameservers,
        List<String> removeNameservers,
        List<ContactReference> addContacts,
        List<ContactReference> removeContacts,
        List<String> addStatuses,
        List<String> removeStatuses,
        String registrant,
        String authInfo)
        implements EppCommand<EmptyResult> {
    public DomainUpdate {
        profileId = profile(profileId);
        name = required(name, "domain name");
        addNameservers = copy(addNameservers);
        removeNameservers = copy(removeNameservers);
        addContacts = copy(addContacts);
        removeContacts = copy(removeContacts);
        addStatuses = copy(addStatuses);
        removeStatuses = copy(removeStatuses);
        registrant = optional(registrant);
        authInfo = optional(authInfo);
        if (addNameservers.isEmpty()
                && removeNameservers.isEmpty()
                && addContacts.isEmpty()
                && removeContacts.isEmpty()
                && addStatuses.isEmpty()
                && removeStatuses.isEmpty()
                && registrant.isBlank()
                && authInfo.isBlank())
            throw new IllegalArgumentException("domain:update has no changes");
    }

    @Override
    public String toString() {
        return "DomainUpdate[profileId=" + profileId + ", name=" + name + ", authInfo=***]";
    }

    public static final class Builder {
        private final ProfileId profileId;
        private String name, registrant, authInfo;
        private final List<String> addNameservers = new ArrayList<>(),
                removeNameservers = new ArrayList<>();
        private final List<ContactReference> addContacts = new ArrayList<>(),
                removeContacts = new ArrayList<>();
        private final List<String> addStatuses = new ArrayList<>(),
                removeStatuses = new ArrayList<>();

        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public Builder addNameserver(String value) {
            addNameservers.add(required(value, "nameserver"));
            return this;
        }

        public Builder removeNameserver(String value) {
            removeNameservers.add(required(value, "nameserver"));
            return this;
        }

        public Builder addContact(String type, String id) {
            addContacts.add(new ContactReference(type, id));
            return this;
        }

        public Builder removeContact(String type, String id) {
            removeContacts.add(new ContactReference(type, id));
            return this;
        }

        public Builder addStatus(String value) {
            addStatuses.add(required(value, "status"));
            return this;
        }

        public Builder removeStatus(String value) {
            removeStatuses.add(required(value, "status"));
            return this;
        }

        public Builder registrant(String value) {
            registrant = value;
            return this;
        }

        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        public DomainUpdate build() {
            return new DomainUpdate(
                    profileId,
                    name,
                    addNameservers,
                    removeNameservers,
                    addContacts,
                    removeContacts,
                    addStatuses,
                    removeStatuses,
                    registrant,
                    authInfo);
        }
    }
}
