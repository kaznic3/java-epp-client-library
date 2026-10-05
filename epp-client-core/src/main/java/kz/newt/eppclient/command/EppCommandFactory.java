package kz.newt.eppclient.command;

import kz.newt.eppclient.profile.ProfileId;

/** Minimal abstract factory bound to one profile. */
public interface EppCommandFactory {
    ProfileId profileId();

    ContactRules contactRules();

    ContactCreate.Builder contactCreate();

    ContactInfo.Builder contactInfo();

    ContactDelete.Builder contactDelete();
}
