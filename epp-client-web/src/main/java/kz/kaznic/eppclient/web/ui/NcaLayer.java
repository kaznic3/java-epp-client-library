package kz.kaznic.eppclient.web.ui;

import com.vaadin.flow.dom.Element;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;

/**
 * Asks the NCALayer program on the operator's computer (wss://127.0.0.1:13579) to sign a document
 * as a detached CMS (CAdES-BES); the GOST 2015 timestamp is added afterwards by {@link
 * kz.kaznic.eppclient.web.session.CadesTimestamp}. The key and its password stay in NCALayer's own
 * window; the page only receives the signature. The script is sent with each call, so the
 * precompiled frontend bundle is not involved.
 */
final class NcaLayer {
    private static final String SCRIPT = load();

    private NcaLayer() {}

    /**
     * Starts signing in the browser of {@code element}'s UI. Completes with the Base64 CMS, or
     * exceptionally with a Russian message for the operator.
     */
    static CompletableFuture<String> sign(Element element, byte[] document, boolean testKeys) {
        CompletableFuture<String> result = new CompletableFuture<>();
        element.executeJs(SCRIPT, Base64.getEncoder().encodeToString(document), testKeys)
                .then(
                        String.class,
                        result::complete,
                        error ->
                                result.completeExceptionally(
                                        new IllegalStateException(explain(error))));
        return result;
    }

    /** Turns the script's rejection reason into an operator message. */
    static String explain(String error) {
        String reason = error == null ? "" : error.replaceFirst("^(Error: )+", "").trim();
        if (reason.contains("unavailable"))
            return "NCALayer не отвечает (wss://127.0.0.1:13579). Требуется запустить NCALayer и повторить подписание.";
        if (reason.contains("cancelled")) return "Подписание отменено в NCALayer.";
        if (reason.contains("closed")) return "NCALayer закрыл соединение до получения подписи.";
        int details = reason.indexOf("error:");
        return "NCALayer вернул ошибку: "
                + (details >= 0 ? reason.substring(details + "error:".length()) : reason);
    }

    private static String load() {
        try (InputStream in = NcaLayer.class.getResourceAsStream("ncalayer-sign.js")) {
            if (in == null) throw new IllegalStateException("ncalayer-sign.js is missing");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
