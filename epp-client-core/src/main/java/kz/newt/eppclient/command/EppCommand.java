package kz.newt.eppclient.command;

import java.util.Set;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.response.EppResponseData;

/** Типизированная команда EPP, привязанная к одной версии спецификации KazNIC. */
public sealed interface EppCommand<R extends EppResponseData>
        permits ContactCreate,
                ContactUpdate,
                ContactDelete,
                ContactInfo,
                ContactCheck,
                ContactTransfer,
                AccountInfo,
                PollRequest,
                PollAck,
                DomainRestore,
                DomainCheck,
                DomainInfo,
                DomainCreate,
                DomainUpdate,
                DomainDelete,
                DomainRenew,
                DomainTransfer,
                HostCheck,
                HostInfo,
                HostCreate,
                HostUpdate,
                HostDelete,
                RawEppCommand {
    EppSpecification specification();

    String operation();

    default String requiredObjectUri() {
        if (operation().startsWith("contact:")) return kz.newt.eppclient.EppXml.CONTACT_URI;
        if (operation().startsWith("domain:")) return kz.newt.eppclient.EppXml.DOMAIN_URI;
        if (operation().startsWith("host:")) return kz.newt.eppclient.EppXml.HOST_URI;
        return null;
    }

    /** Расширения, которые должны быть объявлены сервером до отправки команды. */
    default Set<String> requiredExtensionUris() {
        return Set.of();
    }
}
