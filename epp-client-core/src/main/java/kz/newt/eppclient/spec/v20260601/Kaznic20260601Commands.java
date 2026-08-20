package kz.newt.eppclient.spec.v20260601;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import kz.newt.eppclient.EppSettings;
import kz.newt.eppclient.command.AccountField;
import kz.newt.eppclient.command.ContactAuthInfo;
import kz.newt.eppclient.command.ContactCheck;
import kz.newt.eppclient.command.ContactDelete;
import kz.newt.eppclient.command.ContactDisclosure;
import kz.newt.eppclient.command.ContactDisclosureField;
import kz.newt.eppclient.command.ContactInfo;
import kz.newt.eppclient.command.ContactPhone;
import kz.newt.eppclient.command.ContactResidenceDetails;
import kz.newt.eppclient.command.ContactStatusChange;
import kz.newt.eppclient.command.ContactTransfer;
import kz.newt.eppclient.command.DnsSecCreate;
import kz.newt.eppclient.command.DnsSecDsData;
import kz.newt.eppclient.command.DnsSecKeyData;
import kz.newt.eppclient.command.DnsSecUpdate;
import kz.newt.eppclient.command.DomainCheck;
import kz.newt.eppclient.command.DomainContact;
import kz.newt.eppclient.command.DomainCreate;
import kz.newt.eppclient.command.DomainDelete;
import kz.newt.eppclient.command.DomainDigitalSignature;
import kz.newt.eppclient.command.DomainInfo;
import kz.newt.eppclient.command.DomainPeriod;
import kz.newt.eppclient.command.DomainRenew;
import kz.newt.eppclient.command.DomainRestore;
import kz.newt.eppclient.command.DomainStatus;
import kz.newt.eppclient.command.DomainTransfer;
import kz.newt.eppclient.command.EppCommand;
import kz.newt.eppclient.command.HostAddress;
import kz.newt.eppclient.command.HostCheck;
import kz.newt.eppclient.command.HostCreate;
import kz.newt.eppclient.command.HostDelete;
import kz.newt.eppclient.command.HostInfo;
import kz.newt.eppclient.command.HostStatus;
import kz.newt.eppclient.command.HostUpdate;
import kz.newt.eppclient.command.PollAck;
import kz.newt.eppclient.command.PollRequest;
import kz.newt.eppclient.command.PostalInfo;
import kz.newt.eppclient.command.RawEppCommand;
import kz.newt.eppclient.command.RgpRestoreReport;
import kz.newt.eppclient.command.ServerLocation;
import kz.newt.eppclient.protocol.EppXmlBinding;
import kz.newt.eppclient.xml.contactext.ContactExtCreate;
import kz.newt.eppclient.xml.contactext.ContactExtUpdate;
import kz.newt.eppclient.xml.contactext.ResidenceDetails;
import kz.newt.eppclient.xml.epp.CommandType;
import kz.newt.eppclient.xml.epp.CredsOptionsType;
import kz.newt.eppclient.xml.epp.Epp;
import kz.newt.eppclient.xml.epp.ExtAnyType;
import kz.newt.eppclient.xml.epp.ExtURIType;
import kz.newt.eppclient.xml.epp.LoginSvcType;
import kz.newt.eppclient.xml.epp.LoginType;
import kz.newt.eppclient.xml.epp.PollOpType;
import kz.newt.eppclient.xml.epp.PollType;
import kz.newt.eppclient.xml.epp.ReadWriteType;
import kz.newt.eppclient.xml.epp.TransferOpType;
import kz.newt.eppclient.xml.epp.TransferType;
import kz.newt.eppclient.xml.kzlaw20.DigitalSignature;
import kz.newt.eppclient.xml.kzlaw20.DigitalSignatures;
import kz.newt.eppclient.xml.kzlaw20.KzLawCreate;
import kz.newt.eppclient.xml.kzlaw20.KzLawUpdate;
import kz.newt.eppclient.xml.srvloc.SrvLocCreate;
import kz.newt.eppclient.xml.srvloc.SrvLocUpdate;

/**
 * Собирает дерево JAXB для каждой команды профиля KazNIC 2026-06-01.
 *
 * <p>По одному {@code protected}-методу на семейство команд: следующая спецификация наследует этот
 * класс и переопределяет только то, что у неё действительно отличается.
 */
public class Kaznic20260601Commands {

    /**
     * Строит {@code <epp>} для команды. {@link RawEppCommand} сюда не попадает: его XML уходит на
     * сервер как есть, мимо маршаллера.
     */
    public final Epp tree(EppCommand<?> command, String transactionId) {
        CommandType body =
                switch (command) {
                    case RawEppCommand ignored ->
                            throw new IllegalStateException(
                                    "Raw commands are sent as is and are never marshalled");
                    case ContactCheck check -> contactCheck(check);
                    case kz.newt.eppclient.command.ContactCreate create -> contactCreate(create);
                    case ContactInfo info -> contactInfo(info);
                    case kz.newt.eppclient.command.ContactUpdate update -> contactUpdate(update);
                    case ContactDelete delete -> contactDelete(delete);
                    case ContactTransfer transfer -> contactTransfer(transfer);
                    case DomainCheck check -> domainCheck(check);
                    case DomainCreate create -> domainCreate(create);
                    case DomainInfo info -> domainInfo(info);
                    case kz.newt.eppclient.command.DomainUpdate update -> domainUpdate(update);
                    case DomainDelete delete -> domainDelete(delete);
                    case DomainRenew renew -> domainRenew(renew);
                    case DomainTransfer transfer -> domainTransfer(transfer);
                    case DomainRestore restore -> domainRestore(restore);
                    case HostCheck check -> hostCheck(check);
                    case HostCreate create -> hostCreate(create);
                    case HostInfo info -> hostInfo(info);
                    case HostUpdate update -> hostUpdate(update);
                    case HostDelete delete -> hostDelete(delete);
                    case kz.newt.eppclient.command.AccountInfo info -> accountInfo(info);
                    case PollRequest ignored -> poll(PollOpType.REQ, null);
                    case PollAck ack -> poll(PollOpType.ACK, ack.messageId());
                };
        body.setClTRID(transactionId);
        return root(body);
    }

    public final Epp login(
            EppSettings settings,
            List<String> objectUris,
            List<String> extensionUris,
            String transactionId) {
        CredsOptionsType options = new CredsOptionsType();
        options.setVersion("1.0");
        options.setLang("en");

        LoginSvcType services = new LoginSvcType();
        services.getObjURIs().addAll(objectUris);
        if (!extensionUris.isEmpty()) {
            ExtURIType extensions = new ExtURIType();
            extensions.getExtURIs().addAll(extensionUris);
            services.setSvcExtension(extensions);
        }

        LoginType login = new LoginType();
        login.setClID(settings.login());
        login.setPw(settings.password());
        login.setOptions(options);
        login.setSvcs(services);

        CommandType body = new CommandType();
        body.setLogin(login);
        body.setClTRID(transactionId);
        return root(body);
    }

    /** Кадр hello: единственная команда без clTRID. */
    public final Epp hello() {
        Epp epp = new Epp();
        epp.setHello(EppXmlBinding.emptyElement());
        return epp;
    }

    public final Epp logout(String transactionId) {
        CommandType body = new CommandType();
        body.setLogout(EppXmlBinding.emptyElement());
        body.setClTRID(transactionId);
        return root(body);
    }

    // --- contact ----------------------------------------------------------

    protected CommandType contactCheck(ContactCheck command) {
        kz.newt.eppclient.xml.contact.Check check = new kz.newt.eppclient.xml.contact.Check();
        check.getIds().addAll(command.ids());
        return command(Section.CHECK, check);
    }

    protected CommandType contactCreate(kz.newt.eppclient.command.ContactCreate command) {
        kz.newt.eppclient.xml.contact.Create create = new kz.newt.eppclient.xml.contact.Create();
        create.setId(command.id());
        for (PostalInfo postal : command.postalInfos()) {
            create.getPostalInfos().add(postalInfo(postal));
        }
        create.setVoice(phone(command.voicePhone()));
        create.setFax(phone(command.faxPhone()));
        create.setEmail(command.email());
        create.setAuthInfo(contactAuthInfo(command.authInfoData()));
        create.setDisclose(disclose(command.disclosure()));

        CommandType body = command(Section.CREATE, create);
        if (command instanceof ContactCreate profile && profile.hasResidenceDetails()) {
            body.setExtension(
                    extension(ContactExtCreate.of(residence(profile.residenceDetails()))));
        }
        return body;
    }

    protected CommandType contactInfo(ContactInfo command) {
        kz.newt.eppclient.xml.contact.AuthIDType info =
                new kz.newt.eppclient.xml.contact.AuthIDType();
        info.setId(command.id());
        info.setAuthInfo(contactAuthInfo(command.authInfoData()));
        return command(
                Section.INFO, new kz.newt.eppclient.xml.contact.ObjectFactory().createInfo(info));
    }

    protected CommandType contactUpdate(kz.newt.eppclient.command.ContactUpdate command) {
        kz.newt.eppclient.xml.contact.Update update = new kz.newt.eppclient.xml.contact.Update();
        update.setId(command.id());
        if (!command.addedStatuses().isEmpty()) {
            update.setAdd(contactStatuses(command.addedStatusChanges()));
        }
        if (!command.removedStatuses().isEmpty()) {
            update.setRem(contactStatuses(command.removedStatusChanges()));
        }
        if (command.hasChgChanges()) update.setChg(contactChange(command));

        CommandType body = command(Section.UPDATE, update);
        if (command instanceof ContactUpdate profile && profile.hasResidenceDetails()) {
            body.setExtension(
                    extension(ContactExtUpdate.of(residence(profile.residenceDetails()))));
        }
        return body;
    }

    protected CommandType contactDelete(ContactDelete command) {
        kz.newt.eppclient.xml.contact.Delete delete = new kz.newt.eppclient.xml.contact.Delete();
        delete.setId(command.id());
        return command(Section.DELETE, delete);
    }

    protected CommandType contactTransfer(ContactTransfer command) {
        kz.newt.eppclient.xml.contact.AuthIDType transfer =
                new kz.newt.eppclient.xml.contact.AuthIDType();
        transfer.setId(command.id());
        transfer.setAuthInfo(contactAuthInfo(command.authInfoData()));
        return transfer(
                command.transferOperation().value(),
                new kz.newt.eppclient.xml.contact.ObjectFactory().createTransfer(transfer));
    }

    // --- domain -----------------------------------------------------------

    protected CommandType domainCheck(DomainCheck command) {
        kz.newt.eppclient.xml.domain.Check check = new kz.newt.eppclient.xml.domain.Check();
        check.getNames().addAll(command.names());
        return command(Section.CHECK, check);
    }

    protected CommandType domainCreate(DomainCreate command) {
        kz.newt.eppclient.xml.domain.Create create = new kz.newt.eppclient.xml.domain.Create();
        create.setName(command.name());
        create.setPeriod(period(command.period()));
        if (!command.nameServers().isEmpty()) {
            kz.newt.eppclient.xml.domain.NsType servers = new kz.newt.eppclient.xml.domain.NsType();
            servers.getHostObjs().addAll(command.nameServers());
            create.setNs(servers);
        }
        create.setRegistrant(command.registrant());
        for (DomainContact contact : command.contacts()) {
            create.getContacts().add(domainContact(contact));
        }
        create.setAuthInfo(domainAuthInfo(command.authInfo()));

        CommandType body = command(Section.CREATE, create);
        List<Object> extensions = new ArrayList<>();
        if (command.serverLocation() != null) {
            extensions.add(serverLocationCreate(command.serverLocation()));
        }
        if (command.registrationPurpose() != null) {
            KzLawCreate kzLaw = new KzLawCreate();
            kzLaw.registrationPurpose = command.registrationPurpose();
            extensions.add(kzLaw);
        }
        if (command.dnsSec() != null) extensions.add(dnsSecCreate(command.dnsSec()));
        if (!extensions.isEmpty()) body.setExtension(extension(extensions));
        return body;
    }

    protected CommandType domainInfo(DomainInfo command) {
        kz.newt.eppclient.xml.domain.InfoNameType name =
                new kz.newt.eppclient.xml.domain.InfoNameType();
        name.setValue(command.name());
        name.setHosts(kz.newt.eppclient.xml.domain.HostsType.fromValue(command.hosts().value()));
        kz.newt.eppclient.xml.domain.Info info = new kz.newt.eppclient.xml.domain.Info();
        info.setName(name);
        info.setAuthInfo(domainAuthInfo(command.authInfo()));
        return command(Section.INFO, info);
    }

    protected CommandType domainUpdate(kz.newt.eppclient.command.DomainUpdate command) {
        kz.newt.eppclient.xml.domain.Update update = new kz.newt.eppclient.xml.domain.Update();
        update.setName(command.name());
        if (command.hasAdditions()) {
            update.setAdd(
                    domainAddRem(
                            command.addedNameServers(),
                            command.addedContacts(),
                            command.addedStatuses()));
        }
        if (command.hasRemovals()) {
            update.setRem(
                    domainAddRem(
                            command.removedNameServers(),
                            command.removedContacts(),
                            command.removedStatuses()));
        }
        if (command.hasChanges()) update.setChg(domainChange(command));

        CommandType body = command(Section.UPDATE, update);
        List<Object> extensions = new ArrayList<>();
        if (command.serverLocation() != null) {
            extensions.add(serverLocationUpdate(command.serverLocation()));
        }
        List<DomainDigitalSignature> signatures =
                command instanceof DomainUpdate profile ? profile.digitalSignatures() : List.of();
        if (command.registrationPurpose() != null || !signatures.isEmpty()) {
            KzLawUpdate kzLaw = new KzLawUpdate();
            kzLaw.registrationPurpose = command.registrationPurpose();
            if (!signatures.isEmpty()) kzLaw.digitalSignatures = digitalSignatures(signatures);
            extensions.add(kzLaw);
        }
        if (command.dnsSec() != null) extensions.add(dnsSecUpdate(command.dnsSec()));
        if (!extensions.isEmpty()) body.setExtension(extension(extensions));
        return body;
    }

    protected CommandType domainDelete(DomainDelete command) {
        kz.newt.eppclient.xml.domain.Delete delete = new kz.newt.eppclient.xml.domain.Delete();
        delete.setName(command.name());
        return command(Section.DELETE, delete);
    }

    protected CommandType domainRenew(DomainRenew command) {
        kz.newt.eppclient.xml.domain.Renew renew = new kz.newt.eppclient.xml.domain.Renew();
        renew.setName(command.name());
        renew.setCurExpDate(command.currentExpirationDate());
        renew.setPeriod(period(command.period()));
        return command(Section.RENEW, renew);
    }

    protected CommandType domainTransfer(DomainTransfer command) {
        kz.newt.eppclient.xml.domain.Transfer transfer =
                new kz.newt.eppclient.xml.domain.Transfer();
        transfer.setName(command.name());
        transfer.setPeriod(period(command.period()));
        transfer.setAuthInfo(domainAuthInfo(command.authInfo()));
        return transfer(command.transferOperation().value(), transfer);
    }

    protected CommandType domainRestore(DomainRestore command) {
        kz.newt.eppclient.xml.domain.Update update = new kz.newt.eppclient.xml.domain.Update();
        update.setName(command.name());
        update.setChg(new kz.newt.eppclient.xml.domain.ChgType());

        kz.newt.eppclient.xml.rgp.RestoreType restore = new kz.newt.eppclient.xml.rgp.RestoreType();
        restore.setOp(
                kz.newt.eppclient.xml.rgp.RgpOpType.fromValue(command.restoreOperation().value()));
        if (command.report() != null) restore.setReport(restoreReport(command.report()));
        kz.newt.eppclient.xml.rgp.Update rgp = new kz.newt.eppclient.xml.rgp.Update();
        rgp.setRestore(restore);

        CommandType body = command(Section.UPDATE, update);
        body.setExtension(extension(rgp));
        return body;
    }

    // --- host -------------------------------------------------------------

    protected CommandType hostCheck(HostCheck command) {
        kz.newt.eppclient.xml.host.Check check = new kz.newt.eppclient.xml.host.Check();
        check.getNames().addAll(command.names());
        return command(Section.CHECK, check);
    }

    protected CommandType hostCreate(HostCreate command) {
        kz.newt.eppclient.xml.host.Create create = new kz.newt.eppclient.xml.host.Create();
        create.setName(command.name());
        for (HostAddress address : command.addresses()) create.getAddrs().add(hostAddress(address));
        return command(Section.CREATE, create);
    }

    protected CommandType hostInfo(HostInfo command) {
        kz.newt.eppclient.xml.host.SNameType info = new kz.newt.eppclient.xml.host.SNameType();
        info.setName(command.name());
        return command(
                Section.INFO, new kz.newt.eppclient.xml.host.ObjectFactory().createInfo(info));
    }

    protected CommandType hostUpdate(HostUpdate command) {
        kz.newt.eppclient.xml.host.Update update = new kz.newt.eppclient.xml.host.Update();
        update.setName(command.name());
        if (command.hasAdditions()) {
            update.setAdd(hostAddRem(command.addedAddresses(), command.addedStatuses()));
        }
        if (command.hasRemovals()) {
            update.setRem(hostAddRem(command.removedAddresses(), command.removedStatuses()));
        }
        if (command.newName() != null) {
            kz.newt.eppclient.xml.host.ChgType change = new kz.newt.eppclient.xml.host.ChgType();
            change.setName(command.newName());
            update.setChg(change);
        }
        return command(Section.UPDATE, update);
    }

    protected CommandType hostDelete(HostDelete command) {
        kz.newt.eppclient.xml.host.SNameType delete = new kz.newt.eppclient.xml.host.SNameType();
        delete.setName(command.name());
        return command(
                Section.DELETE,
                new kz.newt.eppclient.xml.host.ObjectFactory().createDelete(delete));
    }

    // --- реестр -----------------------------------------------------------

    protected CommandType accountInfo(kz.newt.eppclient.command.AccountInfo command) {
        kz.newt.eppclient.xml.account.AccountInfo info =
                new kz.newt.eppclient.xml.account.AccountInfo();
        Set<AccountField> fields = command.fields();
        if (fields.contains(AccountField.BALANCE)) {
            info.balance = kz.newt.eppclient.xml.account.AccountInfo.marker();
        }
        if (fields.contains(AccountField.CREDIT_LIMIT)) {
            info.creditLimit = kz.newt.eppclient.xml.account.AccountInfo.marker();
        }
        if (fields.contains(AccountField.LOCKED_AMOUNT)) {
            info.lockedAmount = kz.newt.eppclient.xml.account.AccountInfo.marker();
        }
        if (fields.contains(AccountField.LOCKED_DOMAINS)) {
            info.lockedDomains = kz.newt.eppclient.xml.account.AccountInfo.marker();
        }
        return command(Section.INFO, info);
    }

    protected CommandType poll(PollOpType operation, String messageId) {
        PollType poll = new PollType();
        poll.setOp(operation);
        poll.setMsgID(messageId);
        CommandType body = new CommandType();
        body.setPoll(poll);
        return body;
    }

    // --- общие части ------------------------------------------------------

    /** Элемент внутри {@code <command>}, в который кладётся объектная часть. */
    protected enum Section {
        CHECK,
        CREATE,
        INFO,
        UPDATE,
        DELETE,
        RENEW
    }

    protected final CommandType command(Section section, Object payload) {
        CommandType body = new CommandType();
        ReadWriteType wrapper = section(payload);
        switch (section) {
            case CHECK -> body.setCheck(wrapper);
            case CREATE -> body.setCreate(wrapper);
            case INFO -> body.setInfo(wrapper);
            case UPDATE -> body.setUpdate(wrapper);
            case DELETE -> body.setDelete(wrapper);
            case RENEW -> body.setRenew(wrapper);
        }
        return body;
    }

    protected final ExtAnyType extension(Object element) {
        return extension(List.of(element));
    }

    protected final ExtAnyType extension(List<Object> elements) {
        ExtAnyType extension = new ExtAnyType();
        extension.getAnies().addAll(elements);
        return extension;
    }

    protected Epp root(CommandType body) {
        Epp epp = new Epp();
        epp.setCommand(body);
        return epp;
    }

    protected ReadWriteType section(Object payload) {
        ReadWriteType wrapper = new ReadWriteType();
        wrapper.setAny(payload);
        return wrapper;
    }

    protected CommandType transfer(String operation, Object payload) {
        TransferType transfer = new TransferType();
        transfer.setOp(TransferOpType.fromValue(operation));
        transfer.setAny(payload);
        CommandType body = new CommandType();
        body.setTransfer(transfer);
        return body;
    }

    protected ResidenceDetails residence(ContactResidenceDetails details) {
        return ResidenceDetails.of(
                details.country(), details.externalIdType(), details.externalIdValue());
    }

    protected kz.newt.eppclient.xml.contact.ChgType contactChange(
            kz.newt.eppclient.command.ContactUpdate command) {
        kz.newt.eppclient.xml.contact.ChgType change = new kz.newt.eppclient.xml.contact.ChgType();
        if (command.hasPostalChanges()) {
            for (PostalInfo postal : command.postalInfos()) {
                change.getPostalInfos().add(changedPostalInfo(postal));
            }
        }
        if (command.voicePhone() != null) change.setVoice(phone(command.voicePhone()));
        if (command.clearVoice()) change.setVoice(new kz.newt.eppclient.xml.contact.E164Type());
        if (command.faxPhone() != null) change.setFax(phone(command.faxPhone()));
        if (command.clearFax()) change.setFax(new kz.newt.eppclient.xml.contact.E164Type());
        change.setEmail(command.email());
        if (command.newAuthInfo() != null) {
            change.setAuthInfo(contactAuthInfo(command.newAuthInfoData()));
        }
        if (command.clearAuthInfo()) {
            kz.newt.eppclient.xml.contact.AuthInfoType empty =
                    new kz.newt.eppclient.xml.contact.AuthInfoType();
            empty.setPw(new kz.newt.eppclient.xml.eppcom.PwAuthInfoType());
            change.setAuthInfo(empty);
        }
        change.setDisclose(disclose(command.disclosure()));
        return change;
    }

    protected kz.newt.eppclient.xml.domain.ChgType domainChange(
            kz.newt.eppclient.command.DomainUpdate command) {
        kz.newt.eppclient.xml.domain.ChgType change = new kz.newt.eppclient.xml.domain.ChgType();
        change.setRegistrant(command.registrant());
        if (command.newAuthInfo() != null || command.clearAuthInfo()) {
            kz.newt.eppclient.xml.domain.AuthInfoChgType authInfo =
                    new kz.newt.eppclient.xml.domain.AuthInfoChgType();
            if (command.newAuthInfo() != null) {
                kz.newt.eppclient.xml.eppcom.PwAuthInfoType password =
                        new kz.newt.eppclient.xml.eppcom.PwAuthInfoType();
                password.setValue(command.newAuthInfo());
                authInfo.setPw(password);
            } else {
                authInfo.setNull(EppXmlBinding.emptyElement());
            }
            change.setAuthInfo(authInfo);
        }
        return change;
    }

    protected kz.newt.eppclient.xml.contact.PostalInfoType postalInfo(PostalInfo postal) {
        kz.newt.eppclient.xml.contact.PostalInfoType result =
                new kz.newt.eppclient.xml.contact.PostalInfoType();
        result.setType(postalType(postal));
        result.setName(postal.name());
        result.setOrg(postal.organization());
        result.setAddr(address(postal));
        return result;
    }

    protected kz.newt.eppclient.xml.contact.ChgPostalInfoType changedPostalInfo(PostalInfo postal) {
        kz.newt.eppclient.xml.contact.ChgPostalInfoType result =
                new kz.newt.eppclient.xml.contact.ChgPostalInfoType();
        result.setType(postalType(postal));
        result.setName(postal.name());
        result.setOrg(postal.organization());
        result.setAddr(address(postal));
        return result;
    }

    protected kz.newt.eppclient.xml.contact.PostalInfoEnumType postalType(PostalInfo postal) {
        return kz.newt.eppclient.xml.contact.PostalInfoEnumType.fromValue(postal.type().value());
    }

    protected kz.newt.eppclient.xml.contact.AddrType address(PostalInfo postal) {
        kz.newt.eppclient.xml.contact.AddrType address =
                new kz.newt.eppclient.xml.contact.AddrType();
        address.getStreets().addAll(postal.streets());
        address.setCity(postal.city());
        address.setSp(postal.province());
        address.setPc(postal.postalCode());
        address.setCc(postal.country());
        return address;
    }

    protected kz.newt.eppclient.xml.contact.E164Type phone(ContactPhone phone) {
        if (phone == null) return null;
        kz.newt.eppclient.xml.contact.E164Type result =
                new kz.newt.eppclient.xml.contact.E164Type();
        result.setValue(phone.number());
        result.setX(phone.extension());
        return result;
    }

    protected kz.newt.eppclient.xml.contact.AuthInfoType contactAuthInfo(ContactAuthInfo authInfo) {
        if (authInfo == null) return null;
        kz.newt.eppclient.xml.eppcom.PwAuthInfoType password =
                new kz.newt.eppclient.xml.eppcom.PwAuthInfoType();
        password.setValue(authInfo.password());
        password.setRoid(authInfo.roid());
        kz.newt.eppclient.xml.contact.AuthInfoType result =
                new kz.newt.eppclient.xml.contact.AuthInfoType();
        result.setPw(password);
        return result;
    }

    protected kz.newt.eppclient.xml.domain.AuthInfoType domainAuthInfo(String password) {
        if (password == null) return null;
        kz.newt.eppclient.xml.eppcom.PwAuthInfoType value =
                new kz.newt.eppclient.xml.eppcom.PwAuthInfoType();
        value.setValue(password);
        kz.newt.eppclient.xml.domain.AuthInfoType result =
                new kz.newt.eppclient.xml.domain.AuthInfoType();
        result.setPw(value);
        return result;
    }

    protected kz.newt.eppclient.xml.contact.DiscloseType disclose(ContactDisclosure disclosure) {
        if (disclosure == null) return null;
        kz.newt.eppclient.xml.contact.DiscloseType result =
                new kz.newt.eppclient.xml.contact.DiscloseType();
        result.setFlag(disclosure.allow());
        for (ContactDisclosureField field : disclosure.fields()) {
            switch (field) {
                case NAME_INTERNATIONAL -> result.getNames().add(intLoc("int"));
                case NAME_LOCALIZED -> result.getNames().add(intLoc("loc"));
                case ORGANIZATION_INTERNATIONAL -> result.getOrgs().add(intLoc("int"));
                case ORGANIZATION_LOCALIZED -> result.getOrgs().add(intLoc("loc"));
                case ADDRESS_INTERNATIONAL -> result.getAddrs().add(intLoc("int"));
                case ADDRESS_LOCALIZED -> result.getAddrs().add(intLoc("loc"));
                case VOICE -> result.setVoice(EppXmlBinding.emptyElement());
                case FAX -> result.setFax(EppXmlBinding.emptyElement());
                case EMAIL -> result.setEmail(EppXmlBinding.emptyElement());
            }
        }
        return result;
    }

    protected kz.newt.eppclient.xml.contact.IntLocType intLoc(String type) {
        kz.newt.eppclient.xml.contact.IntLocType result =
                new kz.newt.eppclient.xml.contact.IntLocType();
        result.setType(kz.newt.eppclient.xml.contact.PostalInfoEnumType.fromValue(type));
        return result;
    }

    protected kz.newt.eppclient.xml.contact.AddRemType contactStatuses(
            List<ContactStatusChange> changes) {
        kz.newt.eppclient.xml.contact.AddRemType result =
                new kz.newt.eppclient.xml.contact.AddRemType();
        for (ContactStatusChange change : changes) {
            kz.newt.eppclient.xml.contact.StatusType status =
                    new kz.newt.eppclient.xml.contact.StatusType();
            status.setS(
                    kz.newt.eppclient.xml.contact.StatusValueType.fromValue(
                            change.status().value()));
            status.setValue(change.reason());
            status.setLang(change.language());
            result.getStatuses().add(status);
        }
        return result;
    }

    protected kz.newt.eppclient.xml.domain.PeriodType period(DomainPeriod period) {
        if (period == null) return null;
        kz.newt.eppclient.xml.domain.PeriodType result =
                new kz.newt.eppclient.xml.domain.PeriodType();
        result.setValue(period.value());
        result.setUnit(kz.newt.eppclient.xml.domain.PUnitType.fromValue(period.unit().value()));
        return result;
    }

    protected kz.newt.eppclient.xml.domain.ContactType domainContact(DomainContact contact) {
        kz.newt.eppclient.xml.domain.ContactType result =
                new kz.newt.eppclient.xml.domain.ContactType();
        result.setValue(contact.id());
        result.setType(
                kz.newt.eppclient.xml.domain.ContactAttrType.fromValue(contact.type().value()));
        return result;
    }

    protected kz.newt.eppclient.xml.domain.AddRemType domainAddRem(
            Set<String> nameServers, Set<DomainContact> contacts, Set<DomainStatus> statuses) {
        kz.newt.eppclient.xml.domain.AddRemType result =
                new kz.newt.eppclient.xml.domain.AddRemType();
        if (!nameServers.isEmpty()) {
            kz.newt.eppclient.xml.domain.NsType servers = new kz.newt.eppclient.xml.domain.NsType();
            servers.getHostObjs().addAll(nameServers);
            result.setNs(servers);
        }
        for (DomainContact contact : contacts) result.getContacts().add(domainContact(contact));
        for (DomainStatus status : statuses) {
            kz.newt.eppclient.xml.domain.StatusType value =
                    new kz.newt.eppclient.xml.domain.StatusType();
            value.setS(kz.newt.eppclient.xml.domain.StatusValueType.fromValue(status.value()));
            result.getStatuses().add(value);
        }
        return result;
    }

    protected kz.newt.eppclient.xml.host.AddrType hostAddress(HostAddress address) {
        kz.newt.eppclient.xml.host.AddrType result = new kz.newt.eppclient.xml.host.AddrType();
        result.setValue(address.value());
        result.setIp(kz.newt.eppclient.xml.host.IpType.fromValue(address.version().value()));
        return result;
    }

    protected kz.newt.eppclient.xml.host.AddRemType hostAddRem(
            Set<HostAddress> addresses, Set<HostStatus> statuses) {
        kz.newt.eppclient.xml.host.AddRemType result = new kz.newt.eppclient.xml.host.AddRemType();
        for (HostAddress address : addresses) result.getAddrs().add(hostAddress(address));
        for (HostStatus status : statuses) {
            kz.newt.eppclient.xml.host.StatusType value =
                    new kz.newt.eppclient.xml.host.StatusType();
            value.setS(kz.newt.eppclient.xml.host.StatusValueType.fromValue(status.value()));
            result.getStatuses().add(value);
        }
        return result;
    }

    protected SrvLocCreate serverLocationCreate(ServerLocation location) {
        return SrvLocCreate.of(location.street(), location.city(), location.province());
    }

    protected SrvLocUpdate serverLocationUpdate(ServerLocation location) {
        return SrvLocUpdate.of(location.street(), location.city(), location.province());
    }

    protected DigitalSignatures digitalSignatures(List<DomainDigitalSignature> signatures) {
        DigitalSignatures result = new DigitalSignatures();
        for (DomainDigitalSignature signature : signatures) {
            DigitalSignature item = new DigitalSignature();
            item.actionType = DomainDigitalSignature.ACTION_TYPE;
            item.signatureValue =
                    DigitalSignature.SignatureData.of(
                            DomainDigitalSignature.DOCUMENT_SPECIFICATION,
                            signature.signerRole().name(),
                            signature.value());
            result.digitalSignatures.add(item);
        }
        return result;
    }

    protected Object dnsSecCreate(DnsSecCreate dnsSec) {
        kz.newt.eppclient.xml.secdns.DsOrKeyType data =
                new kz.newt.eppclient.xml.secdns.DsOrKeyType();
        data.setMaxSigLife(dnsSec.maxSignatureLifetime());
        for (DnsSecDsData ds : dnsSec.dsData()) data.getDsDatas().add(dsData(ds));
        for (DnsSecKeyData key : dnsSec.keyData()) data.getKeyDatas().add(keyData(key));
        // Элемент secDNS:create объявлен глобально и без своего класса — нужна обёртка JAXBElement.
        return new kz.newt.eppclient.xml.secdns.ObjectFactory().createCreate(data);
    }

    protected kz.newt.eppclient.xml.secdns.Update dnsSecUpdate(DnsSecUpdate dnsSec) {
        kz.newt.eppclient.xml.secdns.Update result = new kz.newt.eppclient.xml.secdns.Update();
        result.setUrgent(dnsSec.urgent() ? Boolean.TRUE : null);
        if (dnsSec.hasRemovals()) {
            kz.newt.eppclient.xml.secdns.RemType removed =
                    new kz.newt.eppclient.xml.secdns.RemType();
            if (dnsSec.removeAll()) removed.setAll(Boolean.TRUE);
            for (DnsSecDsData ds : dnsSec.removedDsData()) removed.getDsDatas().add(dsData(ds));
            for (DnsSecKeyData key : dnsSec.removedKeyData()) {
                removed.getKeyDatas().add(keyData(key));
            }
            result.setRem(removed);
        }
        if (dnsSec.hasAdditions()) {
            kz.newt.eppclient.xml.secdns.DsOrKeyType added =
                    new kz.newt.eppclient.xml.secdns.DsOrKeyType();
            for (DnsSecDsData ds : dnsSec.addedDsData()) added.getDsDatas().add(dsData(ds));
            for (DnsSecKeyData key : dnsSec.addedKeyData()) added.getKeyDatas().add(keyData(key));
            result.setAdd(added);
        }
        if (dnsSec.maxSignatureLifetime() != null) {
            kz.newt.eppclient.xml.secdns.ChgType change =
                    new kz.newt.eppclient.xml.secdns.ChgType();
            change.setMaxSigLife(dnsSec.maxSignatureLifetime());
            result.setChg(change);
        }
        return result;
    }

    protected kz.newt.eppclient.xml.secdns.DsDataType dsData(DnsSecDsData ds) {
        kz.newt.eppclient.xml.secdns.DsDataType result =
                new kz.newt.eppclient.xml.secdns.DsDataType();
        result.setKeyTag(ds.keyTag());
        result.setAlg((short) ds.algorithm());
        result.setDigestType((short) ds.digestType());
        result.setDigest(ds.digest());
        if (ds.keyData() != null) result.setKeyData(keyData(ds.keyData()));
        return result;
    }

    protected kz.newt.eppclient.xml.secdns.KeyDataType keyData(DnsSecKeyData key) {
        kz.newt.eppclient.xml.secdns.KeyDataType result =
                new kz.newt.eppclient.xml.secdns.KeyDataType();
        result.setFlags(key.flags());
        result.setProtocol((short) key.protocol());
        result.setAlg((short) key.algorithm());
        result.setPubKey(key.publicKey());
        return result;
    }

    protected kz.newt.eppclient.xml.rgp.ReportType restoreReport(RgpRestoreReport report) {
        kz.newt.eppclient.xml.rgp.ReportType result = new kz.newt.eppclient.xml.rgp.ReportType();
        result.setPreData(mixed(report.preDeleteData()));
        result.setPostData(mixed(report.postRestoreData()));
        result.setDelTime(report.deletionTime());
        result.setResTime(report.restoreTime());
        result.setResReason(reportText(report.restoreReason()));
        result.getStatements().add(reportText(report.firstStatement()));
        result.getStatements().add(reportText(report.secondStatement()));
        if (report.other() != null) result.setOther(mixed(report.other()));
        return result;
    }

    protected kz.newt.eppclient.xml.rgp.MixedType mixed(String text) {
        kz.newt.eppclient.xml.rgp.MixedType result = new kz.newt.eppclient.xml.rgp.MixedType();
        result.getContent().add(text);
        return result;
    }

    protected kz.newt.eppclient.xml.rgp.ReportTextType reportText(String text) {
        kz.newt.eppclient.xml.rgp.ReportTextType result =
                new kz.newt.eppclient.xml.rgp.ReportTextType();
        result.getContent().add(text);
        return result;
    }
}
