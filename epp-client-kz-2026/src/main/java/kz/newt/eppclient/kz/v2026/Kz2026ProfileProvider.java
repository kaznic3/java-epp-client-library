package kz.newt.eppclient.kz.v2026;

import kz.newt.eppclient.profile.EppProfile;
import kz.newt.eppclient.profile.EppProfileProvider;

/** {@link java.util.ServiceLoader} entry point that supplies {@link Kz2026Profile#INSTANCE}. */
public final class Kz2026ProfileProvider implements EppProfileProvider {
    /** Creates the provider; ServiceLoader calls it reflectively. */
    public Kz2026ProfileProvider() {}

    /**
     * Returns the KZ 2026 profile.
     *
     * @return {@link Kz2026Profile#INSTANCE}
     */
    @Override
    public EppProfile profile() {
        return Kz2026Profile.INSTANCE;
    }
}
