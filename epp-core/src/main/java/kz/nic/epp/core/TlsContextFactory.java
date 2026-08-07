package kz.nic.epp.core;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.Objects;

public final class TlsContextFactory {
    private TlsContextFactory() {
    }

    public static SSLContext fromKeyStores(Path keyStorePath, char[] keyStorePassword,
                                           Path trustStorePath, char[] trustStorePassword)
            throws EppException {
        try {
            KeyManagerFactory keyManagers = null;
            if (keyStorePath != null) {
                KeyStore keyStore = load(keyStorePath, keyStorePassword);
                keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
                keyManagers.init(keyStore, Objects.requireNonNull(keyStorePassword, "keyStorePassword"));
            }

            TrustManagerFactory trustManagers = null;
            if (trustStorePath != null) {
                KeyStore trustStore = load(trustStorePath, trustStorePassword);
                trustManagers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
                trustManagers.init(trustStore);
            }

            SSLContext context = SSLContext.getInstance("TLS");
            context.init(keyManagers == null ? null : keyManagers.getKeyManagers(),
                    trustManagers == null ? null : trustManagers.getTrustManagers(), null);
            return context;
        } catch (Exception e) {
            throw new EppException("Unable to initialize TLS context", e);
        }
    }

    private static KeyStore load(Path path, char[] password) throws Exception {
        Objects.requireNonNull(path, "path");
        KeyStore store = KeyStore.getInstance(KeyStore.getDefaultType());
        try (InputStream input = Files.newInputStream(path)) {
            store.load(input, password);
        }
        return store;
    }
}
