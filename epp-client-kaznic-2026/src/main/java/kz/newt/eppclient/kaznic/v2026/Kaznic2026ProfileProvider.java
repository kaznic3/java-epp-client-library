package kz.newt.eppclient.kaznic.v2026;

import kz.newt.eppclient.profile.EppProfile;
import kz.newt.eppclient.profile.EppProfileProvider;

/** {@link java.util.ServiceLoader} entry point that supplies {@link Kaznic2026Profile#INSTANCE}. */
public final class Kaznic2026ProfileProvider implements EppProfileProvider {
    /** Creates the provider; ServiceLoader calls it reflectively. */
    public Kaznic2026ProfileProvider() {}

    /**
     * Returns the KazNIC 2026 profile.
     *
     * @return {@link Kaznic2026Profile#INSTANCE}
     */
    @Override
    public EppProfile profile() {
        return Kaznic2026Profile.INSTANCE;
    }
}
