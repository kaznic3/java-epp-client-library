package kz.kaznic.eppclient.web.session;

import java.io.IOException;
import kz.kaznic.eppclient.EppClient;
import kz.kaznic.eppclient.EppWireExchange;
import kz.kaznic.eppclient.profile.v1.RegistrantIdentityDocument;
import kz.kaznic.eppclient.response.ContactInfoResult;
import kz.kaznic.eppclient.response.DomainInfoResult;

/** Read-only lookups beside the form commands: the registrant identity document. */
final class RegistryLookups {
    private RegistryLookups() {}

    /** Uses two read-only EPP commands to build the exact text that the registrant signs. */
    static EppConnectionService.IdentityDocumentResult identityDocument(
            EppClient active, String name) throws IOException {
        EppWireExchange<DomainInfoResult> domain =
                active.executePrepared(
                        active.prepare(active.commands().domainInfo().name(name).build()));
        requireData(domain, "domain:info");
        EppWireExchange<ContactInfoResult> contact =
                active.executePrepared(
                        active.prepare(
                                active.commands()
                                        .contactInfo()
                                        .id(domain.reply().data().registrant())
                                        .build()));
        requireData(contact, "contact:info");
        return new EppConnectionService.IdentityDocumentResult(
                RegistrantIdentityDocument.of(domain.reply().data(), contact.reply().data()),
                domain,
                contact);
    }

    private static void requireData(EppWireExchange<?> exchange, String command) {
        if (!exchange.reply().isSuccess() || exchange.reply().data() == null)
            throw new IllegalStateException(
                    command
                            + " "
                            + exchange.reply().result().code()
                            + " "
                            + exchange.reply().result().message());
    }
}
