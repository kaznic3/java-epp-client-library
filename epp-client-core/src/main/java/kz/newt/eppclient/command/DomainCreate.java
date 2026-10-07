package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.CommandValidation.copy;
import static kz.newt.eppclient.command.CommandValidation.optional;
import static kz.newt.eppclient.command.CommandValidation.profile;
import static kz.newt.eppclient.command.CommandValidation.required;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.response.CreatedResult;

@EppOperation("domain:create")
public record DomainCreate(
        ProfileId profileId,
        String name,
        Integer years,
        List<String> nameservers,
        String registrant,
        List<ContactReference> contacts,
        String authInfo)
        implements EppCommand<CreatedResult> {
    public DomainCreate {
        profileId = profile(profileId);
        name = required(name, "domain name");
        if (years != null && years < 1)
            throw new IllegalArgumentException("years must be positive");
        nameservers = copy(nameservers);
        contacts = copy(contacts);
        registrant = optional(registrant);
        authInfo = required(authInfo, "authInfo");
    }

    @Override
    public String toString() {
        return "DomainCreate[profileId=" + profileId + ", name=" + name + ", authInfo=***]";
    }

    public static final class Builder {
        private final ProfileId profileId;
        private String name, registrant, authInfo;
        private Integer years;
        private final List<String> nameservers = new ArrayList<>();
        private final List<ContactReference> contacts = new ArrayList<>();

        public Builder(ProfileId profileId) {
            this.profileId = profile(profileId);
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public Builder years(int value) {
            years = value;
            return this;
        }

        public Builder nameserver(String value) {
            nameservers.add(required(value, "nameserver"));
            return this;
        }

        public Builder registrant(String value) {
            registrant = value;
            return this;
        }

        public Builder contact(String type, String id) {
            contacts.add(new ContactReference(type, id));
            return this;
        }

        public Builder authInfo(String value) {
            authInfo = value;
            return this;
        }

        public DomainCreate build() {
            return new DomainCreate(
                    profileId, name, years, nameservers, registrant, contacts, authInfo);
        }
    }
}
