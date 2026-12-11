package kz.kaznic.eppclient.web.session;

import static kz.kaznic.eppclient.web.session.FormValues.optional;
import static kz.kaznic.eppclient.web.session.FormValues.required;
import static kz.kaznic.eppclient.web.session.FormValues.value;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kz.kaznic.eppclient.command.ContactCreate;
import kz.kaznic.eppclient.command.ContactUpdate;
import kz.kaznic.eppclient.command.Disclose;
import kz.kaznic.eppclient.command.EppCommandFactory;
import kz.kaznic.eppclient.command.PostalInfo;
import kz.kaznic.eppclient.command.ResidenceDetails;
import kz.kaznic.eppclient.profile.v1.Transliterator;

/** Builds contact commands from the form without bypassing profile validation. */
final class ContactMutationCommands {
    private ContactMutationCommands() {}

    static ContactCreate create(EppCommandFactory factory, String id, Map<String, String> values) {
        String name = value(values, "contactName");
        String organization = value(values, "contactOrganization");
        if (name.isBlank() && organization.isBlank())
            throw new IllegalArgumentException("Требуется имя или организация контакта");
        String street = required(values, "contactStreet", "Требуется улица");
        String city = required(values, "contactCity", "Требуется город");
        String country = required(values, "contactCountry", "Требуется код страны");
        var builder =
                factory.contactCreate()
                        .id(id)
                        .name(latin(name, values))
                        .organization(latin(organization, values))
                        .street(latin(street, values))
                        .city(latin(city, values))
                        .province(latin(value(values, "contactProvince"), values))
                        .postalCode(value(values, "contactPostalCode"))
                        .country(country)
                        .email(required(values, "contactEmail", "Требуется email"))
                        .authInfo(required(values, "contactAuthInfo", "Требуется authInfo"));
        for (String extra : extraStreets(values)) builder.street(latin(extra, values));
        optional(phone(values, "contactVoice", "Телефон"), builder::voice);
        optional(phone(values, "contactFax", "Факс"), builder::fax);
        if (localPostal(values)) builder.localPostalInfo(postal(values, "loc", false));
        ResidenceDetails residence = residence(values);
        if (residence != null) builder.residenceDetails(residence);
        if ("true".equals(value(values, "contactHideVoiceEmail")))
            builder.disclose(
                    new Disclose(false, Set.of(Disclose.Field.VOICE, Disclose.Field.EMAIL)));
        return builder.build();
    }

    static ContactUpdate update(EppCommandFactory factory, String id, Map<String, String> values) {
        var builder = factory.contactUpdate().id(id);
        if (hasPostalChanges(values)) {
            required(values, "contactStreet", "Изменение адреса требует указания улицы");
            required(values, "contactCity", "Изменение адреса требует указания города");
            required(values, "contactCountry", "Изменение адреса требует указания страны");
            if (value(values, "contactName").isBlank()
                    && value(values, "contactOrganization").isBlank())
                throw new IllegalArgumentException(
                        "Данные postalInfo требуют текущего или нового имени либо наименования организации");
            builder.postalInfo(postal(values, "int", true));
            if (localPostal(values)) builder.postalInfo(postal(values, "loc", false));
        }
        optional(phone(values, "contactVoice", "Телефон"), builder::voice);
        if ("true".equals(value(values, "contactClearFax"))) builder.fax("");
        else optional(phone(values, "contactFax", "Факс"), builder::fax);
        optional(value(values, "contactEmail"), builder::email);
        if ("true".equals(value(values, "contactClearAuthInfo"))) builder.authInfo("");
        else optional(value(values, "contactAuthInfo"), builder::authInfo);
        ResidenceDetails residence = residence(values);
        if (residence != null) builder.residenceDetails(residence);
        if ("true".equals(value(values, "contactHideVoiceEmail")))
            builder.disclose(
                    new Disclose(false, Set.of(Disclose.Field.VOICE, Disclose.Field.EMAIL)));
        return builder.build();
    }

    /** A number typed as 8 701…, +7 701… or 7 701… in the EPP form +7.7011234567. */
    private static String phone(Map<String, String> values, String key, String field) {
        return PhoneNumbers.toEpp(value(values, key), field);
    }

    private static PostalInfo postal(
            Map<String, String> values, String type, boolean transliterate) {
        String name = value(values, "contactName");
        String organization = value(values, "contactOrganization");
        List<String> streets = new ArrayList<>();
        streets.add(value(values, "contactStreet"));
        streets.addAll(extraStreets(values));
        if (transliterate) {
            name = latin(name, values);
            organization = latin(organization, values);
            streets.replaceAll(street -> latin(street, values));
        }
        String city = value(values, "contactCity");
        String province = value(values, "contactProvince");
        if (transliterate) {
            city = latin(city, values);
            province = latin(province, values);
        }
        return new PostalInfo(
                type,
                emptyToNull(name),
                emptyToNull(organization),
                streets,
                city,
                emptyToNull(province),
                emptyToNull(value(values, "contactPostalCode")),
                value(values, "contactCountry"));
    }

    private static boolean localPostal(Map<String, String> values) {
        if (!"true".equals(value(values, "contactPreserveLocal"))) return false;
        for (String key :
                List.of(
                        "contactName",
                        "contactOrganization",
                        "contactStreet",
                        "contactStreet2",
                        "contactStreet3",
                        "contactCity",
                        "contactProvince")) {
            if (Transliterator.containsCyrillic(value(values, key))) return true;
        }
        return false;
    }

    private static ResidenceDetails residence(Map<String, String> values) {
        String identifier = value(values, "contactResidenceValue");
        if (identifier.isBlank()) return null;
        return new ResidenceDetails(
                required(values, "contactResidenceCountry", "Требуется страна Residence Details"),
                required(values, "contactResidenceType", "Требуется тип IIN или BIN"),
                identifier);
    }

    private static boolean hasPostalChanges(Map<String, String> values) {
        for (String key :
                List.of(
                        "contactName",
                        "contactOrganization",
                        "contactStreet",
                        "contactStreet2",
                        "contactStreet3",
                        "contactCity",
                        "contactProvince",
                        "contactPostalCode")) {
            if (!value(values, key).isBlank()) return true;
        }
        return false;
    }

    private static List<String> extraStreets(Map<String, String> values) {
        List<String> streets = new ArrayList<>();
        optional(value(values, "contactStreet2"), streets::add);
        optional(value(values, "contactStreet3"), streets::add);
        return streets;
    }

    private static String latin(String source, Map<String, String> values) {
        if (!Transliterator.containsCyrillic(source)) return source;
        String selected = value(values, "contactTransliteration");
        return switch (selected) {
            case "RU" -> Transliterator.transliterate(source, Transliterator.Language.RU);
            case "KK" -> Transliterator.transliterate(source, Transliterator.Language.KK);
            default -> Transliterator.transliterate(source);
        };
    }

    private static String emptyToNull(String value) {
        return value.isBlank() ? null : value;
    }
}
