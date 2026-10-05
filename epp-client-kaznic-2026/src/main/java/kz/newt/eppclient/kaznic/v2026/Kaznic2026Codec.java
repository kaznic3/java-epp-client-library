package kz.newt.eppclient.kaznic.v2026;

import java.util.List;
import java.util.Map;
import kz.newt.eppclient.command.ContactCreate;
import kz.newt.eppclient.command.ResidenceDetails;
import kz.newt.eppclient.profile.ProfileId;
import kz.newt.eppclient.xml.AbstractContactCodec;

public final class Kaznic2026Codec extends AbstractContactCodec {
    public Kaznic2026Codec(ProfileId profileId) {
        super(
                profileId,
                ContactExtensionWire.Create.class,
                ContactExtensionWire.InfoData.class,
                ContactExtensionWire.Residence.class);
    }

    @Override
    protected Object createExtension(ContactCreate command) {
        ResidenceDetails source = command.residenceDetails();
        ContactExtensionWire.Residence residence = new ContactExtensionWire.Residence();
        residence.country = source.country();
        residence.externalIdType = source.externalIdType();
        residence.externalIdValue = source.externalIdValue();
        ContactExtensionWire.Create extension = new ContactExtensionWire.Create();
        extension.residenceDetails = residence;
        return extension;
    }

    @Override
    protected ResidenceDetails residenceDetails(List<Object> extensionValues) {
        for (Object value : extensionValues) {
            if (value instanceof ContactExtensionWire.InfoData info
                    && info.residenceDetails != null) {
                var residence = info.residenceDetails;
                return new ResidenceDetails(
                        residence.country, residence.externalIdType, residence.externalIdValue);
            }
        }
        return null;
    }

    @Override
    protected Map<String, List<String>> namespaceAliases() {
        return Map.of(ContactExtensionWire.NAMESPACE, Kaznic2026Profile.CONTACT_EXTENSION_ALIASES);
    }
}
