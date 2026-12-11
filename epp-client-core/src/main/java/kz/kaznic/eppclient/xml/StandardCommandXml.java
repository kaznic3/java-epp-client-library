package kz.kaznic.eppclient.xml;

import java.util.List;
import kz.kaznic.eppclient.command.ContactCheck;
import kz.kaznic.eppclient.command.ContactCreate;
import kz.kaznic.eppclient.command.ContactDelete;
import kz.kaznic.eppclient.command.ContactInfo;
import kz.kaznic.eppclient.command.ContactReference;
import kz.kaznic.eppclient.command.ContactTransfer;
import kz.kaznic.eppclient.command.ContactUpdate;
import kz.kaznic.eppclient.command.Disclose;
import kz.kaznic.eppclient.command.DomainCheck;
import kz.kaznic.eppclient.command.DomainCreate;
import kz.kaznic.eppclient.command.DomainDelete;
import kz.kaznic.eppclient.command.DomainHostAttribute;
import kz.kaznic.eppclient.command.DomainInfo;
import kz.kaznic.eppclient.command.DomainRenew;
import kz.kaznic.eppclient.command.DomainTransfer;
import kz.kaznic.eppclient.command.DomainUpdate;
import kz.kaznic.eppclient.command.DsData;
import kz.kaznic.eppclient.command.EppCommand;
import kz.kaznic.eppclient.command.HostAddress;
import kz.kaznic.eppclient.command.HostCheck;
import kz.kaznic.eppclient.command.HostCreate;
import kz.kaznic.eppclient.command.HostDelete;
import kz.kaznic.eppclient.command.HostInfo;
import kz.kaznic.eppclient.command.HostUpdate;
import kz.kaznic.eppclient.command.KeyData;
import kz.kaznic.eppclient.command.Poll;
import kz.kaznic.eppclient.command.PostalInfo;
import kz.kaznic.eppclient.command.RgpRestore;
import kz.kaznic.eppclient.command.SecDnsCreate;
import kz.kaznic.eppclient.command.SecDnsUpdate;
import kz.kaznic.eppclient.command.TransferAction;

/** Maps standard command values to JAXB requests; profile extensions stay in the codec. */
final class StandardCommandXml {
    private StandardCommandXml() {}

    static boolean encode(EppCommand<?> command, EppWire.Command target) {
        if (command instanceof ContactCreate create) {
            target.create = container(createRequest(create));
        } else if (command instanceof ContactCheck check) {
            var request = new ContactWire.CheckRequest();
            request.ids.addAll(check.ids());
            target.check = container(request);
        } else if (command instanceof ContactInfo info) {
            var request = new ContactWire.InfoRequest();
            request.id = info.id();
            if (!info.authInfo().isBlank())
                request.auth = new ContactWire.AuthInfo(info.authInfo());
            target.info = container(request);
        } else if (command instanceof ContactDelete delete) {
            var request = new ContactWire.DeleteRequest();
            request.id = delete.id();
            target.delete = container(request);
        } else if (command instanceof ContactUpdate update) {
            target.update = container(contactUpdateRequest(update));
        } else if (command instanceof ContactTransfer transfer) {
            var request = new ContactWire.TransferRequest();
            request.id = transfer.id();
            if (!transfer.authInfo().isBlank())
                request.auth = new ContactWire.AuthInfo(transfer.authInfo());
            target.transfer = transferContainer(request, transfer.action());
        } else if (command instanceof DomainCheck check) {
            var request = new DomainWire.CheckRequest();
            request.names.addAll(check.names());
            target.check = container(request);
        } else if (command instanceof DomainInfo info) {
            var request = new DomainWire.InfoRequest();
            request.name = new DomainWire.Name(info.name(), info.hosts().wireValue());
            if (!info.authInfo().isBlank()) request.auth = new DomainWire.AuthInfo(info.authInfo());
            target.info = container(request);
        } else if (command instanceof DomainCreate create) {
            var request = new DomainWire.CreateRequest();
            request.name = create.name();
            request.period = period(create.years(), create.periodUnit());
            request.ns = nameservers(create.nameservers(), create.hostAttributes());
            request.registrant = blankToNull(create.registrant());
            for (var reference : create.contacts()) request.contacts.add(contact(reference));
            request.auth = new DomainWire.AuthInfo(create.authInfo());
            target.create = container(request);
        } else if (command instanceof DomainDelete delete) {
            var request = new DomainWire.DeleteRequest();
            request.name = delete.name();
            target.delete = container(request);
        } else if (command instanceof DomainUpdate update) {
            target.update = container(domainUpdateRequest(update));
        } else if (command instanceof DomainRenew renew) {
            var request = new DomainWire.RenewRequest();
            request.name = renew.name();
            request.currentExpiration = renew.currentExpiration().toString();
            request.period = period(renew.years(), "y");
            target.renew = container(request);
        } else if (command instanceof DomainTransfer transfer) {
            var request = new DomainWire.TransferRequest();
            request.name = transfer.name();
            request.period = period(transfer.years(), "y");
            if (!transfer.authInfo().isBlank())
                request.auth = new DomainWire.AuthInfo(transfer.authInfo());
            if (request.auth != null && !transfer.authInfoRoid().isBlank())
                request.auth.pw.roid = transfer.authInfoRoid();
            target.transfer = transferContainer(request, transfer.action());
        } else if (command instanceof HostCheck check) {
            var request = new HostWire.CheckRequest();
            request.names.addAll(check.names());
            target.check = container(request);
        } else if (command instanceof HostInfo info) {
            var request = new HostWire.InfoRequest();
            request.name = info.name();
            target.info = container(request);
        } else if (command instanceof HostCreate create) {
            var request = new HostWire.CreateRequest();
            request.name = create.name();
            for (var address : create.addresses()) request.addresses.add(hostAddress(address));
            target.create = container(request);
        } else if (command instanceof HostDelete delete) {
            var request = new HostWire.DeleteRequest();
            request.name = delete.name();
            target.delete = container(request);
        } else if (command instanceof HostUpdate update) {
            var request = new HostWire.UpdateRequest();
            request.name = update.name();
            request.add = hostChangeSet(update.addAddresses(), update.addStatuses());
            request.rem = hostChangeSet(update.removeAddresses(), update.removeStatuses());
            if (!update.newName().isBlank()) {
                request.chg = new HostWire.Change();
                request.chg.name = update.newName();
            }
            target.update = container(request);
        } else if (command instanceof Poll poll) {
            target.poll = new EppWire.PollRequest();
            target.poll.op = poll.acknowledge() ? "ack" : "req";
            target.poll.messageId = poll.acknowledge() ? poll.messageId() : null;
        } else {
            return false;
        }
        return true;
    }

    static EppWire.ObjectContainer container(Object value) {
        EppWire.ObjectContainer container = new EppWire.ObjectContainer();
        container.value = value;
        return container;
    }

    private static ContactWire.CreateRequest createRequest(ContactCreate command) {
        ContactWire.CreateRequest request = new ContactWire.CreateRequest();
        request.id = command.id();
        ContactWire.PostalInfo postal = new ContactWire.PostalInfo();
        postal.type = "int";
        postal.name = blankToNull(command.name());
        postal.organization = blankToNull(command.organization());
        postal.addr = new ContactWire.Address();
        postal.addr.streets.addAll(command.streets());
        postal.addr.city = command.city();
        postal.addr.province = blankToNull(command.province());
        postal.addr.postalCode = blankToNull(command.postalCode());
        postal.addr.country = command.country();
        request.postal.add(postal);
        if (command.localPostalInfo() != null)
            request.postal.add(postalInfo(command.localPostalInfo()));
        request.voice = phone(command.voice());
        request.fax = phone(command.fax());
        request.email = command.email();
        request.auth = new ContactWire.AuthInfo(command.authInfo());
        request.disclose = disclose(command.disclose());
        return request;
    }

    private static ContactWire.Disclose disclose(Disclose source) {
        if (source == null) return null;
        var result = new ContactWire.Disclose();
        result.flag = source.flag() ? "1" : "0";
        for (Disclose.Field field : Disclose.Field.values()) {
            if (!source.fields().contains(field)) continue;
            switch (field.element()) {
                case "name" -> result.names.add(new ContactWire.TypedEmpty(field.type()));
                case "org" -> result.orgs.add(new ContactWire.TypedEmpty(field.type()));
                case "addr" -> result.addrs.add(new ContactWire.TypedEmpty(field.type()));
                case "voice" -> result.voice = new EppWire.Empty();
                case "fax" -> result.fax = new EppWire.Empty();
                case "email" -> result.email = new EppWire.Empty();
                default -> throw new IllegalStateException(field.element());
            }
        }
        return result;
    }

    private static ContactWire.Phone phone(String value) {
        return value == null || value.isBlank() ? null : new ContactWire.Phone(value);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static EppWire.ObjectContainer transferContainer(
            Object request, TransferAction action) {
        var result = container(request);
        result.op = action.wire();
        return result;
    }

    private static DomainWire.Period period(Integer value, String unit) {
        if (value == null) return null;
        var result = new DomainWire.Period();
        result.value = value;
        result.unit = unit;
        return result;
    }

    private static DomainWire.Ns nameservers(
            List<String> names, List<DomainHostAttribute> hostAttributes) {
        if (names.isEmpty() && hostAttributes.isEmpty()) return null;
        var result = new DomainWire.Ns();
        result.hostObjects.addAll(names);
        for (DomainHostAttribute attribute : hostAttributes) {
            var wire = new DomainWire.HostAttribute();
            wire.hostName = attribute.hostName();
            for (HostAddress address : attribute.addresses()) {
                var hostAddress = new DomainWire.HostAttributeAddress();
                hostAddress.ipVersion = address.ipVersion();
                hostAddress.value = address.address();
                wire.addresses.add(hostAddress);
            }
            result.hostAttributes.add(wire);
        }
        return result;
    }

    private static DomainWire.Contact contact(ContactReference source) {
        var result = new DomainWire.Contact();
        result.type = source.type();
        result.id = source.id();
        return result;
    }

    private static DomainWire.UpdateRequest domainUpdateRequest(DomainUpdate update) {
        var request = new DomainWire.UpdateRequest();
        request.name = update.name();
        request.add =
                domainChangeSet(
                        update.addNameservers(),
                        update.addHostAttributes(),
                        update.addContacts(),
                        update.addStatuses());
        request.rem =
                domainChangeSet(
                        update.removeNameservers(),
                        update.removeHostAttributes(),
                        update.removeContacts(),
                        update.removeStatuses());
        boolean restore = update.extensions().stream().anyMatch(RgpRestore.class::isInstance);
        if (!update.registrant().isBlank() || !update.authInfo().isBlank() || restore) {
            // RFC 3915 3.2.1: a restore is carried by a domain:update with an empty domain:chg.
            request.chg = new DomainWire.Change();
            request.chg.registrant = blankToNull(update.registrant());
            if (!update.authInfo().isBlank())
                request.chg.auth = new DomainWire.AuthInfo(update.authInfo());
        }
        return request;
    }

    private static DomainWire.ChangeSet domainChangeSet(
            List<String> names,
            List<DomainHostAttribute> hostAttributes,
            List<ContactReference> contacts,
            List<String> statuses) {
        if (names.isEmpty() && hostAttributes.isEmpty() && contacts.isEmpty() && statuses.isEmpty())
            return null;
        var result = new DomainWire.ChangeSet();
        result.ns = nameservers(names, hostAttributes);
        for (var reference : contacts) result.contacts.add(contact(reference));
        for (String status : statuses) {
            var wire = new DomainWire.Status();
            wire.code = status;
            result.statuses.add(wire);
        }
        return result;
    }

    static SecDnsWire.Create secDnsCreate(SecDnsCreate source) {
        var result = new SecDnsWire.Create();
        result.maxSigLife = source.maxSigLife();
        source.dsData().forEach(ds -> result.dsData.add(dsData(ds)));
        source.keyData().forEach(key -> result.keyData.add(keyData(key)));
        return result;
    }

    static SecDnsWire.Update secDnsUpdate(SecDnsUpdate source) {
        var result = new SecDnsWire.Update();
        result.urgent = source.urgent() ? Boolean.TRUE : null;
        if (source.removeAll() || !source.removeDs().isEmpty() || !source.removeKeys().isEmpty()) {
            result.rem = new SecDnsWire.Remove();
            if (source.removeAll()) result.rem.all = Boolean.TRUE;
            source.removeDs().forEach(ds -> result.rem.dsData.add(dsData(ds)));
            source.removeKeys().forEach(key -> result.rem.keyData.add(keyData(key)));
        }
        if (!source.addDs().isEmpty() || !source.addKeys().isEmpty()) {
            result.add = new SecDnsWire.Add();
            source.addDs().forEach(ds -> result.add.dsData.add(dsData(ds)));
            source.addKeys().forEach(key -> result.add.keyData.add(keyData(key)));
        }
        if (source.maxSigLife() != null) {
            result.chg = new SecDnsWire.Change();
            result.chg.maxSigLife = source.maxSigLife();
        }
        return result;
    }

    private static SecDnsWire.DsData dsData(DsData source) {
        var result = new SecDnsWire.DsData();
        result.keyTag = source.keyTag();
        result.alg = source.algorithm();
        result.digestType = source.digestType();
        result.digest = source.digest();
        result.keyData = source.keyData() == null ? null : keyData(source.keyData());
        return result;
    }

    private static SecDnsWire.KeyData keyData(KeyData source) {
        var result = new SecDnsWire.KeyData();
        result.flags = source.flags();
        result.protocol = source.protocol();
        result.alg = source.algorithm();
        result.pubKey = source.publicKey();
        return result;
    }

    static RgpWire.Update rgpUpdate(RgpRestore source) {
        var result = new RgpWire.Update();
        result.restore = new RgpWire.Restore();
        result.restore.op = source.operation().wire();
        if (source.report() != null) {
            var report = source.report();
            var wire = new RgpWire.Report();
            wire.preData = report.preData();
            wire.postData = report.postData();
            wire.delTime = report.deletedAt().toString();
            wire.resTime = report.restoredAt().toString();
            wire.resReason = report.reason();
            wire.statements.addAll(report.statements());
            wire.other = blankToNull(report.other());
            result.restore.report = wire;
        }
        return result;
    }

    private static HostWire.Address hostAddress(HostAddress source) {
        var result = new HostWire.Address();
        result.value = source.address();
        result.ipVersion = source.ipVersion();
        return result;
    }

    private static HostWire.ChangeSet hostChangeSet(
            List<HostAddress> addresses, List<String> statuses) {
        if (addresses.isEmpty() && statuses.isEmpty()) return null;
        var result = new HostWire.ChangeSet();
        for (var address : addresses) result.addresses.add(hostAddress(address));
        for (String status : statuses) {
            var wire = new HostWire.Status();
            wire.code = status;
            result.statuses.add(wire);
        }
        return result;
    }

    private static ContactWire.ChangeSet contactChangeSet(List<String> statuses) {
        if (statuses.isEmpty()) return null;
        var result = new ContactWire.ChangeSet();
        for (String status : statuses) {
            var wire = new ContactWire.Status();
            wire.code = status;
            result.statuses.add(wire);
        }
        return result;
    }

    private static ContactWire.UpdateRequest contactUpdateRequest(ContactUpdate source) {
        var request = new ContactWire.UpdateRequest();
        request.id = source.id();
        request.add = contactChangeSet(source.addStatuses());
        request.rem = contactChangeSet(source.removeStatuses());
        if (!source.postalInfo().isEmpty()
                || source.voice() != null
                || source.fax() != null
                || source.email() != null
                || source.authInfo() != null
                || source.disclose() != null) {
            request.chg = new ContactWire.Change();
            for (var postal : source.postalInfo()) request.chg.postalInfos.add(postalInfo(postal));
            if (source.voice() != null) request.chg.voice = new ContactWire.Phone(source.voice());
            if (source.fax() != null) request.chg.fax = new ContactWire.Phone(source.fax());
            request.chg.email = source.email();
            if (source.authInfo() != null) {
                request.chg.auth = new ContactWire.AuthInfo();
                if (source.authInfo().isBlank()) request.chg.auth.clear = new EppWire.Empty();
                else request.chg.auth.pw = source.authInfo();
            }
            request.chg.disclose = disclose(source.disclose());
        }
        return request;
    }

    private static ContactWire.PostalInfo postalInfo(PostalInfo source) {
        var result = new ContactWire.PostalInfo();
        result.type = source.type();
        result.name = source.name();
        result.organization = source.organization();
        if (source.city() != null) {
            result.addr = new ContactWire.Address();
            result.addr.streets.addAll(source.streets());
            result.addr.city = source.city();
            result.addr.province = blankToNull(source.province());
            result.addr.postalCode = blankToNull(source.postalCode());
            result.addr.country = source.country();
        }
        return result;
    }
}
