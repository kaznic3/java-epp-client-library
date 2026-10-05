package kz.newt.eppclient.command;

import kz.newt.eppclient.profile.ProfileId;

/** Shared factory implementation; profiles provide only their validation policy. */
public final class DefaultEppCommandFactory implements EppCommandFactory {
    private final ProfileId profileId;
    private final ContactRules rules;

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
}
