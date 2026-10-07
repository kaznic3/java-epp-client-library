package kz.newt.eppclient.kaznic.v2025;

import kz.newt.eppclient.profile.EppProfile;
import kz.newt.eppclient.profile.EppProfileProvider;

public final class Kaznic2025ProfileProvider implements EppProfileProvider {
    @Override
    public EppProfile profile() {
        return Kaznic2025Profile.INSTANCE;
    }
}
