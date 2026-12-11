package kz.kaznic.eppclient.xml;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import kz.kaznic.eppclient.EppClientException;
import kz.kaznic.eppclient.profile.EppGreeting;

/** Decodes an RFC 5730 greeting into {@link EppGreeting}. */
public final class GreetingParser {
    private GreetingParser() {}

    /**
     * Parses greeting XML; blank values are dropped from the advertised sets.
     *
     * @param xml greeting document
     * @return server capabilities
     * @throws EppClientException if the XML is not a greeting, the server answered with a result,
     *     or the greeting lists no versions or languages
     */
    public static EppGreeting parse(String xml) throws EppClientException {
        var envelope = EppXmlBinding.standard().unmarshal(xml, Map.of());
        if (envelope.greeting == null || envelope.greeting.svcMenu == null) {
            if (envelope.response != null && !envelope.response.result.isEmpty()) {
                var result = envelope.response.result.getFirst();
                throw new EppClientException(
                        "Server answered with result "
                                + result.code
                                + " "
                                + (result.msg == null ? "" : result.msg.trim())
                                + " instead of a greeting");
            }
            throw new EppClientException("Server did not send an EPP greeting");
        }
        var greeting = envelope.greeting;
        var menu = greeting.svcMenu;
        Set<String> versions = values(menu.versions);
        Set<String> languages = values(menu.languages);
        if (versions.isEmpty() || languages.isEmpty())
            throw new EppClientException("Greeting has no EPP versions or languages");
        return new EppGreeting(
                greeting.svID,
                versions,
                languages,
                values(menu.objectUris),
                menu.extension == null ? Set.of() : values(menu.extension.extensionUris));
    }

    private static Set<String> values(List<String> values) {
        return values.stream()
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }
}
