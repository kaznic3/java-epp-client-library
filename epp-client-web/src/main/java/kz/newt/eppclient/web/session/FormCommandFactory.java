package kz.newt.eppclient.web.session;

import static kz.newt.eppclient.web.session.FormValues.commaSeparated;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import kz.newt.eppclient.EppClient;
import kz.newt.eppclient.EppPreparedRequest;
import kz.newt.eppclient.command.ContactUpdate;
import kz.newt.eppclient.command.DomainInfo;
import kz.newt.eppclient.command.DomainUpdate;
import kz.newt.eppclient.command.HostCreate;
import kz.newt.eppclient.command.HostUpdate;
import kz.newt.eppclient.command.TransferAction;
import kz.newt.eppclient.kaznic.v2026.AccountInfo;
import kz.newt.eppclient.kaznic.v2026.DigitalSignature;
import kz.newt.eppclient.kaznic.v2026.Kaznic2026Profile;
import kz.newt.eppclient.kaznic.v2026.KaznicCommandFactory;
import kz.newt.eppclient.xml.StandardExtensions;

/** Converts form values to a prepared command on the already selected EPP client. */
final class FormCommandFactory {
    private FormCommandFactory() {}

    static EppPreparedRequest<?> prepare(
            EppClient active,
            String group,
            String operation,
            String identifier,
            Map<String, String> selectedFields)
            throws IOException {
        return switch (group + ':' + operation) {
            case "domain:check" -> {
                var check = active.commands().domainCheck();
                for (String name : commaSeparated(identifier)) check.name(name);
                yield active.prepare(check.build());
            }
            case "domain:info" ->
                    active.prepare(
                            active.commands()
                                    .domainInfo()
                                    .name(identifier)
                                    .hosts(
                                            DomainInfo.Hosts.valueOf(
                                                    selectedFields.getOrDefault(
                                                            "infoHosts", "ALL")))
                                    .authInfo(selectedFields.getOrDefault("authInfo", ""))
                                    .build());
            case "domain:create" ->
                    active.prepare(
                            DomainMutationCommands.create(
                                    active.commands(), identifier, selectedFields));
            case "domain:update" ->
                    active.prepare(
                            DomainMutationCommands.update(
                                    active.commands(), identifier, selectedFields));
            case "domain:status" ->
                    active.prepare(domainStatus(active, identifier, selectedFields));
            case "domain:renew" -> {
                LocalDate expiration;
                try {
                    expiration = LocalDate.parse(selectedFields.get("currentExpiration"));
                } catch (RuntimeException exception) {
                    throw new IllegalArgumentException(
                            "Требуется текущая дата exDate в формате YYYY-MM-DD", exception);
                }
                int years = positiveYears(selectedFields.get("years"));
                yield active.prepare(
                        active.commands()
                                .domainRenew()
                                .name(identifier)
                                .currentExpiration(expiration)
                                .years(years)
                                .build());
            }
            case "domain:transfer" -> {
                TransferAction action =
                        TransferAction.valueOf(selectedFields.get("transferAction"));
                var transfer =
                        active.commands()
                                .domainTransfer()
                                .action(action)
                                .name(identifier)
                                .authInfo(selectedFields.get("authInfo"))
                                .authInfoRoid(selectedFields.get("transferAuthRoid"));
                String period = selectedFields.get("years");
                if (action == TransferAction.REQUEST
                        && period != null
                        && !period.isBlank()
                        && !"0".equals(period)) transfer.years(positiveYears(period));
                yield active.prepare(transfer.build());
            }
            case "domain:delete" ->
                    active.prepare(active.commands().domainDelete().name(identifier).build());
            case "domain:restore" -> {
                if (!active.greeting().extensionUris().contains(StandardExtensions.RGP))
                    throw new UnsupportedOperationException(
                            "Сервер не объявляет расширение rgp-1.0; восстановление недоступно");
                yield active.prepare(
                        DomainMutationCommands.restore(
                                active.commands(), identifier, selectedFields));
            }
            case "contact:check" -> {
                var check = active.commands().contactCheck();
                for (String id : commaSeparated(identifier)) check.id(id);
                yield active.prepare(check.build());
            }
            case "contact:info" ->
                    active.prepare(
                            active.commands()
                                    .contactInfo()
                                    .id(identifier)
                                    .authInfo(selectedFields.getOrDefault("authInfo", ""))
                                    .build());
            case "contact:create" ->
                    active.prepare(
                            ContactMutationCommands.create(
                                    active.commands(), identifier, selectedFields));
            case "contact:update" ->
                    active.prepare(
                            ContactMutationCommands.update(
                                    active.commands(), identifier, selectedFields));
            case "contact:status" ->
                    active.prepare(contactStatus(active, identifier, selectedFields));
            case "contact:transfer" -> {
                TransferAction action =
                        TransferAction.valueOf(selectedFields.get("transferAction"));
                yield active.prepare(
                        active.commands()
                                .contactTransfer()
                                .action(action)
                                .id(identifier)
                                .authInfo(selectedFields.get("authInfo"))
                                .build());
            }
            case "contact:delete" ->
                    active.prepare(active.commands().contactDelete().id(identifier).build());
            case "host:check" -> {
                var check = active.commands().hostCheck();
                for (String name : commaSeparated(identifier)) check.name(name);
                yield active.prepare(check.build());
            }
            case "host:info" ->
                    active.prepare(active.commands().hostInfo().name(identifier).build());
            case "host:create" -> active.prepare(hostCreate(active, identifier, selectedFields));
            case "host:update" -> active.prepare(hostUpdate(active, identifier, selectedFields));
            case "host:delete" ->
                    active.prepare(active.commands().hostDelete().name(identifier).build());
            case "poll:req" -> active.prepare(active.commands().poll().request().build());
            case "poll:ack" ->
                    active.prepare(active.commands().poll().acknowledge(identifier).build());
            case "account:info" -> {
                if (!(active.commands() instanceof KaznicCommandFactory kaznic))
                    throw new UnsupportedOperationException(
                            "Этот профиль не поддерживает account:info");
                var account = kaznic.accountInfo();
                for (String item : commaSeparated(selectedFields.get("accountItems")))
                    account.item(AccountInfo.Item.valueOf(item));
                yield active.prepare(account.build());
            }
            case "tools:sign-send" -> {
                if (!Kaznic2026Profile.advertises(
                        active.greeting(), Kaznic2026Profile.KZ_LAW_EXTENSION_2_ALIASES))
                    throw new UnsupportedOperationException(
                            "Сервер не объявляет kz-law-ext 2.0; отправка подписи недоступна");
                DigitalSignature signature =
                        new DigitalSignature(
                                DigitalSignature.ActionType.REGISTRANT_IDENTITY_VERIFICATION,
                                DigitalSignature.DocSpec.REGISTRANT_IDENTITY_CONFIRMATION_V1,
                                DigitalSignature.SignerRole.valueOf(
                                        selectedFields.get("signatureSignerRole")),
                                selectedFields.get("signatureCms"));
                yield active.prepare(
                        active.commands()
                                .domainUpdate()
                                .name(identifier)
                                .extension(signature)
                                .build());
            }
            default -> throw new IllegalArgumentException("Команда не поддерживается формой");
        };
    }

    private static DomainUpdate domainStatus(
            EppClient client, String name, Map<String, String> fields) {
        List<String> add = commaSeparated(fields.get("addStatus"));
        List<String> remove = commaSeparated(fields.get("removeStatus"));
        requireSeparateUnlock(add, remove);
        var builder = client.commands().domainUpdate().name(name);
        for (String code : add) builder.addStatus(code);
        for (String code : remove) builder.removeStatus(code);
        return builder.build();
    }

    private static ContactUpdate contactStatus(
            EppClient client, String id, Map<String, String> fields) {
        List<String> add = commaSeparated(fields.get("addStatus"));
        List<String> remove = commaSeparated(fields.get("removeStatus"));
        requireSeparateUnlock(add, remove);
        var builder = client.commands().contactUpdate().id(id);
        for (String code : add) builder.addStatus(code);
        for (String code : remove) builder.removeStatus(code);
        return builder.build();
    }

    private static void requireSeparateUnlock(List<String> add, List<String> remove) {
        // The same status in both lists is a contradiction the server rejects with a 2xxx code.
        for (String code : add)
            if (remove.contains(code))
                throw new IllegalArgumentException(
                        "Статус " + code + " указан одновременно для добавления и снятия");
        if (remove.contains("clientUpdateProhibited") && (!add.isEmpty() || remove.size() > 1))
            throw new IllegalArgumentException(
                    "Снятие clientUpdateProhibited выполняется отдельной командой до изменения остальных статусов");
    }

    private static HostCreate hostCreate(
            EppClient client, String name, Map<String, String> fields) {
        var builder = client.commands().hostCreate().name(name);
        for (String address : commaSeparated(fields.get("hostIpv4")))
            builder.address(address, "v4");
        for (String address : commaSeparated(fields.get("hostIpv6")))
            builder.address(address, "v6");
        return builder.build();
    }

    private static HostUpdate hostUpdate(
            EppClient client, String name, Map<String, String> fields) {
        List<String> add = commaSeparated(fields.get("addStatus"));
        List<String> remove = commaSeparated(fields.get("removeStatus"));
        requireSeparateUnlock(add, remove);
        if (remove.contains("clientUpdateProhibited")
                && (!fields.getOrDefault("hostAddIpv4", "").isBlank()
                        || !fields.getOrDefault("hostAddIpv6", "").isBlank()
                        || !fields.getOrDefault("hostRemoveIpv4", "").isBlank()
                        || !fields.getOrDefault("hostRemoveIpv6", "").isBlank()
                        || !fields.getOrDefault("hostNewName", "").isBlank()))
            throw new IllegalArgumentException(
                    "Снятие clientUpdateProhibited выполняется отдельной командой до изменения хоста");
        var builder = client.commands().hostUpdate().name(name);
        for (String address : commaSeparated(fields.get("hostAddIpv4")))
            builder.addAddress(address, "v4");
        for (String address : commaSeparated(fields.get("hostAddIpv6")))
            builder.addAddress(address, "v6");
        for (String address : commaSeparated(fields.get("hostRemoveIpv4")))
            builder.removeAddress(address, "v4");
        for (String address : commaSeparated(fields.get("hostRemoveIpv6")))
            builder.removeAddress(address, "v6");
        for (String code : add) builder.addStatus(code);
        for (String code : remove) builder.removeStatus(code);
        if (!fields.getOrDefault("hostNewName", "").isBlank())
            builder.newName(fields.get("hostNewName"));
        return builder.build();
    }

    private static int positiveYears(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Требуется число лет от 1 до 99", exception);
        }
    }
}
