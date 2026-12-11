package kz.kaznic.eppclient.web.session;

import static kz.kaznic.eppclient.web.session.FormValues.list;
import static kz.kaznic.eppclient.web.session.FormValues.number;
import static kz.kaznic.eppclient.web.session.FormValues.required;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import kz.kaznic.eppclient.command.DomainCreate;
import kz.kaznic.eppclient.command.DomainHostAttribute;
import kz.kaznic.eppclient.command.DomainUpdate;
import kz.kaznic.eppclient.command.DsData;
import kz.kaznic.eppclient.command.EppCommandFactory;
import kz.kaznic.eppclient.command.HostAddress;
import kz.kaznic.eppclient.command.KeyData;
import kz.kaznic.eppclient.command.RgpRestore;
import kz.kaznic.eppclient.command.SecDnsCreate;
import kz.kaznic.eppclient.command.SecDnsUpdate;
import kz.kaznic.eppclient.profile.v1.RegistrationPurpose;
import kz.kaznic.eppclient.profile.v1.ServerLocation;

/** Converts the domain form into the existing typed EPP commands and extensions. */
final class DomainMutationCommands {
    private DomainMutationCommands() {}

    static DomainCreate create(EppCommandFactory factory, String name, Map<String, String> values) {
        String registrant = required(values, "domainRegistrant", "Требуется registrant ID");
        var builder =
                factory.domainCreate()
                        .name(name)
                        .years(number(values, "domainYears", "Требуется период от 1 до 99 лет"))
                        .registrant(registrant)
                        .authInfo(required(values, "domainAuthInfo", "Требуется authInfo домена"));
        boolean hostAttrMode =
                "hostAttr".equals(values.getOrDefault("domainNameserverMode", "hostObj"));
        if (hostAttrMode) {
            for (DomainHostAttribute attribute : hostAttributes(values, "domainHostAttributes"))
                builder.hostAttribute(attribute);
        } else {
            for (String nameserver : list(values, "domainNameservers"))
                builder.nameserver(nameserver);
        }
        if (!"none".equals(values.getOrDefault("domainDnssecCreateMode", "none"))
                && (hostAttrMode
                        ? hostAttributes(values, "domainHostAttributes").isEmpty()
                        : list(values, "domainNameservers").isEmpty()))
            throw new IllegalArgumentException("DNSSEC требует хотя бы одного NS");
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
        for (DomainHostAttribute attribute : hostAttributes(values, "domainAddHostAttributes"))
            builder.addHostAttribute(attribute);
        for (DomainHostAttribute attribute : hostAttributes(values, "domainRemoveHostAttributes"))
            builder.removeHostAttribute(attribute);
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
        String first =
                required(values, "domainRestoreStatement1", "Требуется первое заявление RGP");
        String second = values.getOrDefault("domainRestoreStatement2", "").trim();
        return new RgpRestore.Report(
                required(values, "domainRestorePreData", "Требуется preData"),
                required(values, "domainRestorePostData", "Требуется postData"),
                instant(values, "domainRestoreDeletedAt", "delTime"),
                instant(values, "domainRestoreRestoredAt", "resTime"),
                required(values, "domainRestoreReason", "Требуется resReason"),
                second.isEmpty() ? List.of(first) : List.of(first, second),
                values.getOrDefault("domainRestoreOther", ""));
    }

    private static Instant instant(Map<String, String> values, String key, String label) {
        try {
            return Instant.parse(required(values, key, "Требуется " + label));
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException(
                    label + ": требуется время в UTC, например 2026-10-23T10:00:00Z", exception);
        }
    }

    private static void addCreateExtensions(
            DomainCreate.Builder builder, Map<String, String> values) {
        String purpose = values.getOrDefault("domainPurpose", "").trim();
        if (!purpose.isEmpty()) builder.extension(new RegistrationPurpose(purpose));
        ServerLocation location = location(values);
        if (location != null) builder.extension(location);
        String mode = values.getOrDefault("domainDnssecCreateMode", "none");
        Integer life = optionalNumber(values, "domainMaxSigLife");
        switch (mode) {
            case "none" -> {}
            case "ds" -> builder.extension(new SecDnsCreate(life, dsRecords(values), List.of()));
            case "key" ->
                    builder.extension(new SecDnsCreate(life, List.of(), List.of(key(values))));
            default -> throw new IllegalArgumentException("Неизвестный режим DNSSEC");
        }
    }

    private static void addUpdateExtensions(
            DomainUpdate.Builder builder, Map<String, String> values) {
        String purpose = values.getOrDefault("domainPurpose", "").trim();
        if (!purpose.isEmpty()) builder.extension(new RegistrationPurpose(purpose));
        ServerLocation location = location(values);
        if (location != null) builder.extension(location);
        String action = values.getOrDefault("domainDnssecAction", "keep");
        boolean urgent = Boolean.parseBoolean(values.getOrDefault("domainDnssecUrgent", "false"));
        Integer life = optionalNumber(values, "domainMaxSigLife");
        switch (action) {
            case "keep" -> {}
            case "add" ->
                    builder.extension(
                            new SecDnsUpdate(
                                    urgent,
                                    false,
                                    List.of(),
                                    List.of(),
                                    dsRecords(values),
                                    List.of(),
                                    life));
            case "rem" ->
                    builder.extension(
                            new SecDnsUpdate(
                                    urgent,
                                    false,
                                    dsRecords(values),
                                    List.of(),
                                    List.of(),
                                    List.of(),
                                    life));
            case "add-key" ->
                    builder.extension(
                            new SecDnsUpdate(
                                    urgent,
                                    false,
                                    List.of(),
                                    List.of(),
                                    List.of(),
                                    List.of(key(values)),
                                    life));
            case "rem-key" ->
                    builder.extension(
                            new SecDnsUpdate(
                                    urgent,
                                    false,
                                    List.of(),
                                    List.of(key(values)),
                                    List.of(),
                                    List.of(),
                                    life));
            case "remall" ->
                    builder.extension(
                            new SecDnsUpdate(
                                    urgent, true, List.of(), List.of(), List.of(), List.of(),
                                    life));
            case "life" ->
                    builder.extension(
                            new SecDnsUpdate(
                                    urgent, false, List.of(), List.of(), List.of(), List.of(),
                                    life));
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

    private static List<DsData> dsRecords(Map<String, String> values) {
        java.util.ArrayList<DsData> records = new java.util.ArrayList<>();
        records.add(ds(values));
        for (String line : values.getOrDefault("domainAdditionalDs", "").split("\\R")) {
            if (line.isBlank()) continue;
            String[] fields = line.trim().split("\\s+");
            if (fields.length != 4)
                throw new IllegalArgumentException(
                        "Формат дополнительной DS-записи: keyTag algorithm digestType digest");
            try {
                records.add(
                        new DsData(
                                Integer.parseInt(fields[0]),
                                Integer.parseInt(fields[1]),
                                Integer.parseInt(fields[2]),
                                fields[3],
                                null));
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException("Числовые поля дополнительной DS некорректны");
            }
        }
        return List.copyOf(records);
    }

    private static DsData ds(Map<String, String> values) {
        return new DsData(
                number(values, "domainDsKeyTag", "Требуется DNSSEC keyTag"),
                number(values, "domainDsAlgorithm", "Требуется DNSSEC algorithm"),
                number(values, "domainDsDigestType", "Требуется DNSSEC digestType"),
                required(values, "domainDsDigest", "Требуется DNSSEC digest"),
                Boolean.parseBoolean(values.getOrDefault("domainDsIncludeKey", "false"))
                        ? key(values)
                        : null);
    }

    private static KeyData key(Map<String, String> values) {
        return new KeyData(
                number(values, "domainKeyFlags", "Требуется DNSSEC flags"),
                number(values, "domainKeyProtocol", "Требуется DNSSEC protocol"),
                number(values, "domainKeyAlgorithm", "Требуется DNSSEC algorithm"),
                required(values, "domainKeyPublicKey", "Требуется DNSSEC pubKey"));
    }

    private static Integer optionalNumber(Map<String, String> values, String key) {
        return values.getOrDefault(key, "").isBlank()
                ? null
                : number(values, key, "Требуется положительное значение maxSigLife в секундах");
    }

    private static String[] contactPair(String value) {
        String[] parts = value.split("=", 2);
        if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank())
            throw new IllegalArgumentException("Формат контакта: type=id, например tech=CONTACT1");
        return new String[] {parts[0].trim(), parts[1].trim()};
    }

    private static List<DomainHostAttribute> hostAttributes(
            Map<String, String> values, String key) {
        String input = values.getOrDefault(key, "");
        if (input.isBlank()) return List.of();
        List<DomainHostAttribute> result = new ArrayList<>();
        for (String line : input.split("\\R")) {
            if (line.isBlank()) continue;
            String[] parts = line.trim().split(";");
            List<HostAddress> addresses = new ArrayList<>();
            for (int index = 1; index < parts.length; index++) {
                String[] pair = parts[index].trim().split("=", 2);
                if (pair.length != 2 || !(pair[0].equals("v4") || pair[0].equals("v6")))
                    throw new IllegalArgumentException("Формат NS hostAttr: имя;v4=адрес;v6=адрес");
                addresses.add(new HostAddress(pair[1].trim(), pair[0]));
            }
            result.add(new DomainHostAttribute(parts[0].trim(), addresses));
        }
        return result;
    }

    private static String defaultTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }
}
