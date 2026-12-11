package kz.kaznic.eppclient.command;

import static kz.kaznic.eppclient.command.CommandValidation.copy;

import java.util.List;

/**
 * RFC 5733 contact:postalInfo. {@code int} must use the 7-bit US-ASCII-compatible Latin form;
 * {@code loc} may use any script. A null field is not sent; in contact:update a null name,
 * organization or address leaves the server value unchanged.
 *
 * @param type Postal information form: {@code int} for international or {@code loc} for localized.
 * @param name Contact name.
 * @param organization Contact organization, when supplied.
 * @param streets Street address lines, up to the protocol limit.
 * @param city City name.
 * @param province Province or region.
 * @param postalCode Postal code.
 * @param country Two-letter country code.
 */
public record PostalInfo(
        String type,
        String name,
        String organization,
        List<String> streets,
        String city,
        String province,
        String postalCode,
        String country) {
    /**
     * Validates the postal type and lines. When any address field is present, city and country are
     * required.
     *
     * @throws IllegalArgumentException if the type is not int or loc, a line is invalid, more than
     *     three streets are given, or an address lacks city or country
     */
    public PostalInfo {
        type = CommandValidation.required(type, "postal type");
        if (!type.equals("int") && !type.equals("loc"))
            throw new IllegalArgumentException("Postal type must be int or loc");
        name = name == null ? null : CommandValidation.postalLine(name, "name");
        organization =
                organization == null ? null : CommandValidation.postalLine(organization, "org");
        streets =
                copy(streets).stream().map(s -> CommandValidation.postalLine(s, "street")).toList();
        if (streets.size() > 3) throw new IllegalArgumentException("At most three streets");
        if (!streets.isEmpty()
                || city != null
                || province != null
                || postalCode != null
                || country != null) {
            city = CommandValidation.required(CommandValidation.postalLine(city, "city"), "city");
            province = province == null ? null : CommandValidation.postalLine(province, "sp");
            postalCode = postalCode == null ? null : CommandValidation.postalCode(postalCode);
            country = CommandValidation.country(country, "country");
        }
    }

    /**
     * Indicates whether the entry carries an address.
     *
     * @return true when a city is set
     */
    public boolean hasAddress() {
        return city != null;
    }
}
