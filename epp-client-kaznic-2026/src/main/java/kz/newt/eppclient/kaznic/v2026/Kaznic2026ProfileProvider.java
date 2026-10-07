package kz.newt.eppclient.kaznic.v2026;

import kz.newt.eppclient.profile.EppProfile;
import kz.newt.eppclient.profile.EppProfileProvider;

public final class Kaznic2026ProfileProvider implements EppProfileProvider {
    @Override
    public EppProfile profile() {
        return Kaznic2026Profile.INSTANCE;
    }
}
