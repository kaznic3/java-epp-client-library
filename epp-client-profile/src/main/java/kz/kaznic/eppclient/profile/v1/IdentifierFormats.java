package kz.kaznic.eppclient.profile.v1;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import kz.kaznic.eppclient.command.ResidenceDetails;

/**
 * Residence identifier rules of the registry contact extension (contact-ext-1.0 and appendix 1).
 *
 * <ul>
 *   <li>Schema limits for every country: externalIdType {@code [A-Z]{1,20}}, externalIdValue 1..50
 *       characters.
 *   <li>Only Kazakhstan residents ({@code country=KZ}) are validated by the registry: BIN or IIN of
 *       exactly twelve digits.
 *   <li>The top-10 reference guide lists formats of other countries for user interfaces only; the
 *       registry accepts free values, so {@link #advisory} reports a mismatch without rejecting it.
 * </ul>
 */
public final class IdentifierFormats {
    /**
     * Reference formats from top-10-countries-tax-and-civil-identifiers-reference-guide.
     *
     * @param country ISO 3166 alpha-2 country code
     * @param types externalIdType values the guide lists for the country
     * @param pattern expected format of externalIdValue
     * @param note short Russian hint shown to the user when the value does not match
     */
    public record Reference(String country, List<String> types, Pattern pattern, String note) {}

    /** Reference formats for ten common countries; used for advisory hints only. */
    public static final List<Reference> REFERENCES =
            List.of(
                    reference("KZ", List.of("BIN", "IIN"), "[0-9]{12}", "Строго 12 цифр"),
                    reference("RU", List.of("INN"), "[0-9]{10}|[0-9]{12}", "10 (юр) или 12 (физ)"),
                    reference(
                            "US",
                            List.of("EIN", "SSN"),
                            "[0-9]{2}-[0-9]{7}|[0-9]{3}-[0-9]{2}-[0-9]{4}",
                            "С дефисами"),
                    reference(
                            "CN",
                            List.of("USCC"),
                            "[0-9A-HJ-NP-RT-UW-Y]{18}",
                            "18 знаков (без I, O, S, V, Z)"),
                    reference("DE", List.of("VAT"), "DE[0-9]{9}", "Префикс DE + 9 цифр"),
                    reference(
                            "UZ",
                            List.of("STIR", "PINFL"),
                            "[0-9]{9}|[0-9]{14}",
                            "9 (юр) или 14 (физ)"),
                    reference(
                            "GB",
                            List.of("CRN", "VAT"),
                            "[0-9]{8}|GB[0-9]{9}",
                            "8 цифр или GB + 9 цифр"),
                    reference(
                            "TR",
                            List.of("VKN", "TCKN"),
                            "[0-9]{10}|[0-9]{11}",
                            "10 (юр) или 11 (физ)"),
                    reference("UA", List.of("EDRPOU"), "[0-9]{8}", "Строго 8 цифр для юрлиц"),
                    reference("AE", List.of("TRN"), "100[0-9]{12}", "100 + 12 цифр"));

    private static final Pattern TYPE = Pattern.compile("[A-Z]{1,20}");

    private IdentifierFormats() {}

    /**
     * Registry rules; throws with a readable reason.
     *
     * @param residence residence details to check
     * @throws IllegalArgumentException if the type or value violates the schema, or a Kazakhstan
     *     resident does not use a 12-digit BIN or IIN
     */
    public static void validate(ResidenceDetails residence) {
        if (!TYPE.matcher(residence.externalIdType()).matches())
            throw new IllegalArgumentException(
                    "externalIdType must be 1..20 Latin capital letters, e.g. BIN or IIN");
        String value = residence.externalIdValue();
        if (value.length() > 50 || !value.equals(value.replaceAll("[\\t\\r\\n]", "")))
            throw new IllegalArgumentException(
                    "externalIdValue must be 1..50 characters without tabs or line breaks");
        if ("KZ".equals(residence.country())) {
            if (!residence.externalIdType().equals("BIN")
                    && !residence.externalIdType().equals("IIN"))
                throw new IllegalArgumentException(
                        "Kazakhstan residents use externalIdType BIN or IIN");
            if (!value.matches("[0-9]{12}"))
                throw new IllegalArgumentException(
                        "BIN/IIN of a Kazakhstan resident must be exactly 12 digits");
        }
    }

    /**
     * Warning text when a non-KZ identifier does not match the reference guide.
     *
     * @param residence residence details to compare with the guide
     * @return Russian hint, or empty for KZ, unknown countries and matching values
     */
    public static Optional<String> advisory(ResidenceDetails residence) {
        if ("KZ".equals(residence.country())) return Optional.empty();
        for (Reference reference : REFERENCES) {
            if (!reference.country().equals(residence.country())) continue;
            if (!reference.types().contains(residence.externalIdType())) {
                return Optional.of(
                        "Для страны "
                                + reference.country()
                                + " в справочнике указаны типы "
                                + reference.types()
                                + "; реестр примет и другое значение");
            }
            if (!reference.pattern().matcher(residence.externalIdValue()).matches()) {
                return Optional.of(
                        "Значение не соответствует справочному формату "
                                + reference.country()
                                + " ("
                                + reference.note()
                                + "); реестр проверяет формат только для KZ");
            }
        }
        return Optional.empty();
    }

    private static Reference reference(
            String country, List<String> types, String regex, String note) {
        return new Reference(country, types, Pattern.compile(regex), note);
    }
}
