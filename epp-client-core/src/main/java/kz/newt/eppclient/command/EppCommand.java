package kz.newt.eppclient.command;

import kz.newt.eppclient.profile.ProfileId;

/**
 * Immutable command bound to one exact selected profile.
 *
 * @param <R> Response type produced by executing this command.
 */
public interface EppCommand<R> {
    /**
     * The protocol profile required to execute this command.
     *
     * @return profile identifier
     */
    ProfileId profileId();

    /**
     * Returns the EPP operation name declared by {@link EppOperation}.
     *
     * @return operation name, or the command type name when no annotation is present
     */
    default String operation() {
        EppOperation annotation = getClass().getAnnotation(EppOperation.class);
        if (annotation == null)
            throw new IllegalStateException("Missing @EppOperation on " + getClass());
        return annotation.value();
    }
}
