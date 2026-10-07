package kz.newt.eppclient.command;

import kz.newt.eppclient.profile.ProfileId;

/** Immutable command bound to one exact selected profile. */
public interface EppCommand<R> {
    ProfileId profileId();

    default String operation() {
        EppOperation annotation = getClass().getAnnotation(EppOperation.class);
        if (annotation == null)
            throw new IllegalStateException("Missing @EppOperation on " + getClass());
        return annotation.value();
    }
}
