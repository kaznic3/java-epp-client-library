package kz.newt.eppclient.web.session;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import kz.newt.eppclient.command.DomainCreate;
import kz.newt.eppclient.command.DomainUpdate;
import kz.newt.eppclient.command.DsData;
import kz.newt.eppclient.command.EppCommandFactory;
import kz.newt.eppclient.command.RgpRestore;
import kz.newt.eppclient.command.SecDnsCreate;
import kz.newt.eppclient.command.SecDnsUpdate;
import kz.newt.eppclient.kaznic.v2026.RegistrationPurpose;
import kz.newt.eppclient.kaznic.v2026.ServerLocation;

/** Converts the domain form into the existing typed EPP commands and extensions. */
final class DomainMutationCommands {
    private DomainMutationCommands() {}

    static DomainCreate create(EppCommandFactory factory, String name, Map<String, String> values) {
        String registrant = required(values, "domainRegistrant", "Укажите registrant ID");
        var builder =
                factory.domainCreate()
                        .name(name)
                        .years(number(values, "domainYears", "Укажите период от 1 до 99 лет"))
                        .registrant(registrant)
                        .authInfo(required(values, "domainAuthInfo", "Укажите authInfo домена"));
        for (String nameserver : list(values, "domainNameservers")) builder.nameserver(nameserver);
        if (!values.getOrDefault("domainDsDigest", "").isBlank()
                && list(values, "domainNameservers").isEmpty())
            throw new IllegalArgumentException("Для DNSSEC укажите хотя бы один NS");
        builder.contact("admin", defaultTo(values.get("domainAdmin"), registrant));
        builder.contact("tech", defaultTo(values.get("domainTech"), registrant));
        String billing = values.getOrDefault("domainBilling", "").trim();
        if (!billing.isEmpty()) builder.contact("billing", billing);
        addCreateExtensions(builder, values);
        return builder.build();
    }

    static DomainUpdate update(EppCommandFactory factory, String name, Map<String, String> values) {
        var builder = factory.domainUpdate().name(name);
        for (String nameserver : list(values, "domainAddNameservers"))
            builder.addNameserver(nameserver);
        for (String nameserver : list(values, "domainRemoveNameservers"))
            builder.removeNameserver(nameserver);
        for (String contact : list(values, "domainAddContacts")) {
            String[] pair = contactPair(contact);
            builder.addContact(pair[0], pair[1]);
        }
        for (String contact : list(values, "domainRemoveContacts")) {
            String[] pair = contactPair(contact);
            builder.removeContact(pair[0], pair[1]);
        }
        String registrant = values.getOrDefault("domainRegistrant", "").trim();
        if (!registrant.isEmpty()) builder.registrant(registrant);
        String authInfo = values.getOrDefault("domainAuthInfo", "");
        if (!authInfo.isBlank()) builder.authInfo(authInfo);
        addUpdateExtensions(builder, values);
        return builder.build();
    }

    static DomainUpdate restore(
            EppCommandFactory factory, String name, Map<String, String> values) {
        RgpRestore extension =
                switch (values.getOrDefault("domainRestoreAction", "request")) {
                    case "request" -> RgpRestore.request();
                    case "report" -> RgpRestore.report(restoreReport(values));
                    default -> throw new IllegalArgumentException("Неизвестное действие RGP");
                };
        return factory.domainUpdate().name(name).extension(extension).build();
    }

    private static RgpRestore.Report restoreReport(Map<String, String> values) {
        String first = required(values, "domainRestoreStatement1", "Укажите первое заявление RGP");
        String second = values.getOrDefault("domainRestoreStatement2", "").trim();
        return new RgpRestore.Report(
                required(values, "domainRestorePreData", "Укажите preData"),
                required(values, "domainRestorePostData", "Укажите postData"),
                instant(values, "domainRestoreDeletedAt", "delTime"),
                instant(values, "domainRestoreRestoredAt", "resTime"),
                required(values, "domainRestoreReason", "Укажите resReason"),
                second.isEmpty() ? List.of(first) : List.of(first, second),
                values.getOrDefault("domainRestoreOther", ""));
    }

    private static Instant instant(Map<String, String> values, String key, String label) {
        try {
            return Instant.parse(required(values, key, "Укажите " + label));
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException(
                    label + " укажите в UTC, например 2026-10-23T10:00:00Z", exception);
        }
    }

    private static void addCreateExtensions(
            DomainCreate.Builder builder, Map<String, String> values) {
        String purpose = values.getOrDefault("domainPurpose", "").trim();
        if (!purpose.isEmpty()) builder.extension(new RegistrationPurpose(purpose));
        ServerLocation location = location(values);
        if (location != null) builder.extension(location);
        if (!values.getOrDefault("domainDsDigest", "").isBlank())
            builder.extension(SecDnsCreate.ds(ds(values)));
    }

    private static void addUpdateExtensions(
            DomainUpdate.Builder builder, Map<String, String> values) {
        String purpose = values.getOrDefault("domainPurpose", "").trim();
        if (!purpose.isEmpty()) builder.extension(new RegistrationPurpose(purpose));
        ServerLocation location = location(values);
        if (location != null) builder.extension(location);
        switch (values.getOrDefault("domainDnssecAction", "keep")) {
            case "keep" -> {}
            case "add" -> builder.extension(SecDnsUpdate.addDs(ds(values)));
            case "rem" -> builder.extension(SecDnsUpdate.removeDs(ds(values)));
            case "remall" -> builder.extension(SecDnsUpdate.removeAllRecords());
            default -> throw new IllegalArgumentException("Неизвестное действие DNSSEC");
        }
    }

    private static ServerLocation location(Map<String, String> values) {
        String street = values.getOrDefault("domainSrvStreet", "");
        String city = values.getOrDefault("domainSrvCity", "");
        String province = values.getOrDefault("domainSrvProvince", "");
        if (street.isBlank() && city.isBlank() && province.isBlank()) return null;
        return new ServerLocation(street, city, province);
    }

    private static DsData ds(Map<String, String> values) {
        return new DsData(
                number(values, "domainDsKeyTag", "Укажите DNSSEC keyTag"),
                number(values, "domainDsAlgorithm", "Укажите DNSSEC algorithm"),
                number(values, "domainDsDigestType", "Укажите DNSSEC digestType"),
                required(values, "domainDsDigest", "Укажите DNSSEC digest"));
    }

    private static String[] contactPair(String value) {
        String[] parts = value.split("=", 2);
        if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank())
            throw new IllegalArgumentException(
                    "Контакт укажите как type=id, например tech=CONTACT1");
        return new String[] {parts[0].trim(), parts[1].trim()};
    }

    private static List<String> list(Map<String, String> values, String key) {
        String value = values.getOrDefault(key, "");
        if (value.isBlank()) return List.of();
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toList();
    }

    private static String required(Map<String, String> values, String key, String message) {
        String value = values.getOrDefault(key, "").trim();
        if (value.isEmpty()) throw new IllegalArgumentException(message);
        return value;
    }

    private static int number(Map<String, String> values, String key, String message) {
        try {
            return Integer.parseInt(required(values, key, message));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(message, exception);
        }
    }

    private static String defaultTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }
}
