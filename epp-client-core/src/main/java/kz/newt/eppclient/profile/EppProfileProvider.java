package kz.newt.eppclient.profile;

/** ServiceLoader entry point supplied by every version module. */
public interface EppProfileProvider {
    EppProfile profile();
}
