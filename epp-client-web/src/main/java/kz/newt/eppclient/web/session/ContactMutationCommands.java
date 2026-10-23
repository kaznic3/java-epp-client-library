package kz.newt.eppclient.web.session;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kz.newt.eppclient.command.ContactCreate;
import kz.newt.eppclient.command.ContactUpdate;
import kz.newt.eppclient.command.Disclose;
import kz.newt.eppclient.command.EppCommandFactory;
import kz.newt.eppclient.command.PostalInfo;
import kz.newt.eppclient.command.ResidenceDetails;
import kz.newt.eppclient.kaznic.v2026.Transliterator;

/** Builds contact commands from the form without bypassing profile validation. */
final class ContactMutationCommands {
    private ContactMutationCommands() {}

    static ContactCreate create(EppCommandFactory factory, String id, Map<String, String> values) {
        String name = value(values, "contactName");
        String organization = value(values, "contactOrganization");
        if (name.isBlank() && organization.isBlank())
            throw new IllegalArgumentException("Укажите имя или организацию контакта");
        String street = required(values, "contactStreet", "Укажите улицу");
        String city = required(values, "contactCity", "Укажите город");
        String country = required(values, "contactCountry", "Укажите код страны");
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
                        .email(required(values, "contactEmail", "Укажите email"))
                        .authInfo(required(values, "contactAuthInfo", "Укажите authInfo"));
        for (String extra : extraStreets(values)) builder.street(latin(extra, values));
        optional(value(values, "contactVoice"), builder::voice);
        optional(value(values, "contactFax"), builder::fax);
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
            required(values, "contactStreet", "Для изменения адреса заполните улицу");
            required(values, "contactCity", "Для изменения адреса заполните город");
            required(values, "contactCountry", "Для изменения адреса заполните страну");
            if (value(values, "contactName").isBlank()
                    && value(values, "contactOrganization").isBlank())
                throw new IllegalArgumentException(
                        "Для postalInfo укажите текущее или новое имя/организацию");
            builder.postalInfo(postal(values, "int", true));
            if (localPostal(values)) builder.postalInfo(postal(values, "loc", false));
        }
        optional(value(values, "contactVoice"), builder::voice);
        if ("true".equals(value(values, "contactClearFax"))) builder.fax("");
        else optional(value(values, "contactFax"), builder::fax);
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
                required(values, "contactResidenceCountry", "Укажите страну Residence Details"),
                required(values, "contactResidenceType", "Укажите тип IIN или BIN"),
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

    private static String value(Map<String, String> values, String key) {
        return values.getOrDefault(key, "").trim();
    }

    private static String required(Map<String, String> values, String key, String message) {
        String result = value(values, key);
        if (result.isBlank()) throw new IllegalArgumentException(message);
        return result;
    }

    private static String emptyToNull(String value) {
        return value.isBlank() ? null : value;
    }

    private static void optional(String value, java.util.function.Consumer<String> receiver) {
        if (!value.isBlank()) receiver.accept(value);
    }
}
