package kz.newt.eppclient.kaznic.v2025;

import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.xml.AbstractEppCodec;

/** Standard RFC 5733 contact codec without registry extensions. */
public final class Kaznic2025Codec extends AbstractEppCodec {
    public Kaznic2025Codec(ProfileId profileId) {
        super(profileId);
    }
}
