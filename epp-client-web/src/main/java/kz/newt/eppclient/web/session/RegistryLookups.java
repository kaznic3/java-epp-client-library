package kz.newt.eppclient.web.session;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import kz.newt.eppclient.EppClient;
import kz.newt.eppclient.EppWireExchange;
import kz.newt.eppclient.command.DomainNames;
import kz.newt.eppclient.kaznic.v2026.RegistrantIdentityDocument;
import kz.newt.eppclient.response.ContactInfoResult;
import kz.newt.eppclient.response.DomainInfoResult;
import kz.newt.rdap.PublicDomainLookup;
import kz.newt.rdap.RdapClient;
import kz.newt.rdap.RdapSummary;

/** Read-only lookups beside the form commands: the registrant identity document and RDAP. */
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

    static EppConnectionService.RdapLookupResult rdap(String type, String query, String baseUrl)
            throws IOException, InterruptedException {
        RdapClient rdap = new RdapClient(serviceBase(type, query, baseUrl), Duration.ofSeconds(15));
        RdapClient.Response response =
                switch (type) {
                    case "domain" -> rdap.domain(query);
                    case "nameserver" -> rdap.nameserver(query);
                    case "entity" -> rdap.entity(query);
                    case "domains" -> rdap.searchDomains(query);
                    case "help" -> rdap.help();
                    default -> throw new IllegalArgumentException("Неизвестный тип RDAP");
                };
        return new EppConnectionService.RdapLookupResult(
                response, RdapSummary.lines(response.json()));
    }

    /**
     * The RDAP service to ask: the typed address, otherwise the KazNIC RDAP for names in .kz and
     * .қаз (the IANA bootstrap does not list these zones), otherwise null for the IANA bootstrap.
     */
    static URI serviceBase(String type, String query, String baseUrl) {
        if (baseUrl != null && !baseUrl.isBlank()) return URI.create(baseUrl.trim());
        return ("domain".equals(type) || "nameserver".equals(type)) && kaznicName(query)
                ? PublicDomainLookup.KAZNIC_BASE
                : null;
    }

    /** True for a valid name under .kz or .қаз (xn--80ao21a). */
    static boolean kaznicName(String query) {
        if (query == null || query.isBlank()) return false;
        try {
            String name = DomainNames.normalize(query, "domain name");
            return DomainNames.isWithin(name, "kz") || DomainNames.isWithin(name, "xn--80ao21a");
        } catch (IllegalArgumentException invalid) {
            return false;
        }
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
