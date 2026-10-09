package kz.newt.eppclient.xml;

import java.util.List;
import java.util.UUID;
import kz.newt.eppclient.EppClientException;

public final class SessionXml {
    private SessionXml() {}

    public static String hello() {
        var envelope = new EppWire.Envelope();
        envelope.hello = new EppWire.Empty();
        return marshal(envelope);
    }

    public static String commandHello() {
        var envelope = command();
        envelope.command.hello = new EppWire.Empty();
        return marshal(envelope);
    }

    public static String login(
            String clientId, String password, List<String> objectUris, List<String> extensionUris) {
        return login(clientId, password, objectUris, extensionUris, "en");
    }

    public static String login(
            String clientId,
            String password,
            List<String> objectUris,
            List<String> extensionUris,
            String language) {
        return login(clientId, password, null, objectUris, extensionUris, language);
    }

    /** RFC 5730 2.9.1.1 login; {@code newPassword} is sent as newPW when not blank. */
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
