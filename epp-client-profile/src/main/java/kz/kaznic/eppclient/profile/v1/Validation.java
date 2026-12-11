package kz.kaznic.eppclient.profile.v1;

import java.util.List;
import kz.kaznic.eppclient.command.ContactCreate;
import kz.kaznic.eppclient.command.ContactUpdate;
import kz.kaznic.eppclient.command.DomainCheck;
import kz.kaznic.eppclient.command.DomainCreate;
import kz.kaznic.eppclient.command.DomainDelete;
import kz.kaznic.eppclient.command.DomainInfo;
import kz.kaznic.eppclient.command.DomainNames;
import kz.kaznic.eppclient.command.DomainRenew;
import kz.kaznic.eppclient.command.DomainTransfer;
import kz.kaznic.eppclient.command.DomainUpdate;
import kz.kaznic.eppclient.command.EppCommand;
import kz.kaznic.eppclient.command.PostalInfo;
import kz.kaznic.eppclient.command.ResidenceDetails;

/**
 * Rules of the .KZ registry documentation release 01.06.2026 that go beyond the RFC syntax:
 *
 * <ul>
 *   <li>Appendix 1: a contact has a personal name (individual) or an organization (legal entity);
 *       every text field outside {@code postalInfo type="loc"} is Latin (transliterated); residence
 *       details follow {@link IdentifierFormats}.
 *   <li>The registry serves the .KZ and .ҚАЗ ({@code xn--80ao21a}) zones.
 *   <li>A domain is created with a registrant; that contact must carry residenceDetails, which only
 *       the server can check at that moment.
 * </ul>
 */
public final class Validation {
    /** Zones served by the registry in ASCII form: .kz and .қаз. */
    public static final List<String> ZONES = List.of("kz", "xn--80ao21a");

    private Validation() {}

    /**
     * Applies the registry rules to a command before it is encoded.
     *
     * @param command command to check; commands without registry rules pass unchanged
     * @throws IllegalArgumentException if a domain is outside the registry zones, a domain is
     *     created without a registrant, or contact text or residence details break appendix 1
     */
    public static void validate(EppCommand<?> command) {
        switch (command) {
            case ContactCreate create -> contactCreate(create);
            case ContactUpdate update -> contactUpdate(update);
            case DomainCreate create -> {
                zone(create.name());
                Delegation.validate(
                        Delegation.names(create.nameservers(), create.hostAttributes()));
                if (create.registrant().isEmpty())
                    throw new IllegalArgumentException(
                            "The registry requires a registrant for domain:create");
            }
            case DomainUpdate update -> zone(update.name());
            case DomainCheck check -> check.names().forEach(Validation::zone);
            case DomainInfo info -> zone(info.name());
            case DomainDelete delete -> zone(delete.name());
            case DomainRenew renew -> zone(renew.name());
            case DomainTransfer transfer -> zone(transfer.name());
            default -> {}
        }
    }

    /**
     * Rejects names outside the registry zones.
     *
     * @param asciiName normalized ASCII domain name
     * @throws IllegalArgumentException if the name is not below .kz or .қаз
     */
    public static void zone(String asciiName) {
        if (ZONES.stream().noneMatch(zone -> DomainNames.isWithin(asciiName, zone))) {
            throw new IllegalArgumentException(
                    "Domain "
                            + DomainNames.toUnicode(asciiName)
                            + " is outside the registry zones .kz and .қаз");
        }
    }

    private static void contactCreate(ContactCreate create) {
        latin("name", create.name());
        latin("org", create.organization());
        for (String street : create.streets()) latin("street", street);
        latin("city", create.city());
        latin("sp", create.province());
        latin("pc", create.postalCode());
        latin("email", create.email());
        if (create.residenceDetails() != null)
            IdentifierFormats.validate(create.residenceDetails());
    }

    private static void contactUpdate(ContactUpdate update) {
        for (PostalInfo postal : update.postalInfo()) {
            if (!"int".equals(postal.type())) continue;
            latin("name", postal.name());
            latin("org", postal.organization());
            for (String street : postal.streets()) latin("street", street);
            latin("city", postal.city());
            latin("sp", postal.province());
            latin("pc", postal.postalCode());
        }
        latin("email", update.email());
        ResidenceDetails residence = update.residenceDetails();
        if (residence != null) IdentifierFormats.validate(residence);
    }

    private static void latin(String field, String value) {
        if (value == null || value.isEmpty() || Transliterator.isLatin(value)) return;
        throw new IllegalArgumentException(
                "Field "
                        + field
                        + " must be written in Latin letters (registry appendix 1); suggested: "
                        + Transliterator.transliterate(value));
    }
}
