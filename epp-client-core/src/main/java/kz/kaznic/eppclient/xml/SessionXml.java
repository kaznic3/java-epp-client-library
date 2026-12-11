package kz.kaznic.eppclient.xml;

import java.util.List;
import java.util.UUID;
import kz.kaznic.eppclient.EppClientException;

/**
 * Builds session-level EPP documents: hello, login and logout. Login XML contains credentials and
 * must not be logged unredacted.
 */
public final class SessionXml {
    private SessionXml() {}

    /**
     * Builds the RFC 5730 {@code <hello/>} document.
     *
     * @return hello XML
     */
    public static String hello() {
        var envelope = new EppWire.Envelope();
        envelope.hello = new EppWire.Empty();
        return marshal(envelope);
    }

    /**
     * Builds a hello wrapped in a {@code <command>} element, for registries that expect it.
     *
     * @return command hello XML
     */
    public static String commandHello() {
        var envelope = command();
        envelope.command.hello = new EppWire.Empty();
        return marshal(envelope);
    }

    /**
     * Builds a login without password change in English.
     *
     * @param clientId registrar client identifier
     * @param password current password; sensitive data
     * @param objectUris object namespaces requested for the session
     * @param extensionUris extension namespaces; an empty list omits svcExtension
     * @return login XML containing credentials
     */
    public static String login(
            String clientId, String password, List<String> objectUris, List<String> extensionUris) {
        return login(clientId, password, objectUris, extensionUris, "en");
    }

    /**
     * Builds a login without password change.
     *
     * @param clientId registrar client identifier
     * @param password current password; sensitive data
     * @param objectUris object namespaces requested for the session
     * @param extensionUris extension namespaces; an empty list omits svcExtension
     * @param language response language advertised by the server
     * @return login XML containing credentials
     */
    public static String login(
            String clientId,
            String password,
            List<String> objectUris,
            List<String> extensionUris,
            String language) {
        return login(clientId, password, null, objectUris, extensionUris, language);
    }

    /**
     * RFC 5730 2.9.1.1 login; {@code newPassword} is sent as newPW when not blank.
     *
     * @param clientId registrar client identifier
     * @param password current password; sensitive data
     * @param newPassword replacement password, or null/empty to keep the current one
     * @param objectUris object namespaces requested for the session
     * @param extensionUris extension namespaces; an empty list omits svcExtension
     * @param language response language advertised by the server
     * @return login XML containing credentials, with a fresh client transaction identifier
     */
    public static String login(
            String clientId,
            String password,
            String newPassword,
            List<String> objectUris,
            List<String> extensionUris,
            String language) {
        var envelope = command();
        var login = new EppWire.Login();
        login.clID = clientId;
        login.pw = password;
        login.newPW = newPassword == null || newPassword.isEmpty() ? null : newPassword;
        login.options = new EppWire.Options();
        login.options.version = "1.0";
        login.options.lang = language;
        login.svcs = new EppWire.Services();
        login.svcs.objectUris.addAll(objectUris);
        if (!extensionUris.isEmpty()) {
            login.svcs.extension = new EppWire.ServiceExtension();
            login.svcs.extension.extensionUris.addAll(extensionUris);
        }
        envelope.command.login = login;
        envelope.command.clTRID = "login-" + UUID.randomUUID();
        return marshal(envelope);
    }

    /**
     * Builds a logout command with a fresh client transaction identifier.
     *
     * @return logout XML
     */
    public static String logout() {
        var envelope = command();
        envelope.command.logout = new EppWire.Empty();
        envelope.command.clTRID = "logout-" + UUID.randomUUID();
        return marshal(envelope);
    }

    private static EppWire.Envelope command() {
        var envelope = new EppWire.Envelope();
        envelope.command = new EppWire.Command();
        return envelope;
    }

    private static String marshal(EppWire.Envelope envelope) {
        try {
            return EppXmlBinding.standard().marshal(envelope);
        } catch (EppClientException exception) {
            throw new IllegalStateException("Cannot marshal EPP session message", exception);
        }
    }
}
