package kz.nic.eppclient.profile.kz;

import kz.nic.eppclient.profile.EppProfile;
import kz.nic.eppclient.profile.EppProfileProvider;

/** {@link java.util.ServiceLoader} entry point that supplies {@link KzProfile#INSTANCE}. */
public final class KzProfileProvider implements EppProfileProvider {
    /** Creates the provider; ServiceLoader calls it reflectively. */
    public KzProfileProvider() {}

    /**
     * Returns the .KZ profile.
     *
     * @return {@link KzProfile#INSTANCE}
     */
    @Override
    public EppProfile profile() {
        return KzProfile.INSTANCE;
    }
}
