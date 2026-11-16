package kz.newt.eppclient.profile;

/** ServiceLoader entry point supplied by every version module. */
public interface EppProfileProvider {
    /**
     * Creates or returns the profile supplied by this module.
     *
     * @return non-null profile
     */
    EppProfile profile();
}
