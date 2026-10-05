package kz.newt.eppclient.kaznic.v2025;

import java.util.ArrayList;
import java.util.List;
import kz.newt.eppclient.command.ContactRules;
import kz.newt.eppclient.command.DefaultEppCommandFactory;
import kz.newt.eppclient.command.EppCommandFactory;
import kz.newt.eppclient.profile.EppGreeting;
import kz.newt.eppclient.profile.EppProfile;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.profile.ProfileMatch;
import kz.newt.eppclient.xml.ContactWire;
import kz.newt.eppclient.xml.EppCodec;

/** Working test profile based on the earlier KazNIC contact contract. */
public final class Kaznic2025Profile implements EppProfile {
    public static final ProfileId ID = new ProfileId("kaznic", "2025");
    public static final Kaznic2025Profile INSTANCE = new Kaznic2025Profile();

    private final EppCommandFactory commands =
            new DefaultEppCommandFactory(ID, ContactRules.standard());
    private final EppCodec codec = new Kaznic2025Codec(ID);

    private Kaznic2025Profile() {}

    @Override
    public ProfileId id() {
        return ID;
    }

    @Override
    public int priority() {
        return 2025;
    }

    @Override
    public EppCommandFactory commands() {
        return commands;
    }

    @Override
    public EppCodec codec() {
        return codec;
    }

    @Override
    public ProfileMatch match(EppGreeting greeting) {
        List<String> reasons = new ArrayList<>();
        if (!greeting.versions().contains("1.0")) reasons.add("server does not advertise EPP 1.0");
        if (!greeting.objectUris().contains(ContactWire.CONTACT)) {
            reasons.add("server does not advertise " + ContactWire.CONTACT);
        }
        return reasons.isEmpty() ? ProfileMatch.success() : new ProfileMatch(false, reasons);
    }
}
