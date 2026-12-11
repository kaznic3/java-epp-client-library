package kz.kaznic.eppclient.response;

import java.util.List;
import kz.kaznic.eppclient.command.ResidenceDetails;

/**
 * Typed contact:info data returned by the registry.
 *
 * @param id Client identifier of the contact object.
 * @param roid Registry object identifier assigned by the server.
 * @param name Contact name.
 * @param organization Contact organization, when supplied.
 * @param streets Contact street address lines.
 * @param city Contact city.
 * @param province Contact province or region.
 * @param postalCode Contact postal code.
 * @param country Contact country code.
 * @param voice Contact voice telephone number.
 * @param fax Contact fax number.
 * @param email Contact email address.
 * @param residenceDetails .KZ registry residence details, when returned.
 * @param statuses Statuses currently assigned to the contact.
 * @param sponsoringClientId Identifier of the sponsoring registrar.
 */
public record ContactInfoResult(
        String id,
        String roid,
        String name,
        String organization,
        List<String> streets,
        String city,
        String province,
        String postalCode,
        String country,
        String voice,
        String fax,
        String email,
        ResidenceDetails residenceDetails,
        List<String> statuses,
        String sponsoringClientId) {
    /** Copies nullable collection components to immutable lists. */
    public ContactInfoResult {
        streets = streets == null ? List.of() : List.copyOf(streets);
        statuses = statuses == null ? List.of() : List.copyOf(statuses);
        sponsoringClientId = sponsoringClientId == null ? "" : sponsoringClientId;
    }

    /**
     * Creates contact information without statuses or sponsoring client details.
     *
     * @param id client identifier of the contact object
     * @param roid registry object identifier assigned by the server
     * @param name contact name
     * @param organization contact organization
     * @param streets street address lines
     * @param city city
     * @param province province or region
     * @param postalCode postal code
     * @param country two-letter country code
     * @param voice voice telephone number
     * @param fax fax number
     * @param email email address
     * @param residenceDetails .KZ registry residence details, when returned
     */
    public ContactInfoResult(
            String id,
            String roid,
            String name,
            String organization,
            List<String> streets,
            String city,
            String province,
            String postalCode,
            String country,
            String voice,
            String fax,
            String email,
            ResidenceDetails residenceDetails) {
        this(
                id,
                roid,
                name,
                organization,
                streets,
                city,
                province,
                postalCode,
                country,
                voice,
                fax,
                email,
                residenceDetails,
                List.of(),
                "");
    }

    /**
     * RFC 5733 2.3: the contact is referenced by another object, for example as a registrant.
     *
     * @return {@code true} when another object references this contact
     */
    public boolean linked() {
        return statuses.contains("linked");
    }
}
