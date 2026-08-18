package kz.newt.eppclient;

import java.nio.file.Path;

/** Optional explicit client-key and trust-store configuration for mutual TLS. */
public record EppTlsSettings(
        Path keyStore,
        String keyStorePassword,
        String keyStoreType,
        Path trustStore,
        String trustStorePassword,
        String trustStoreType) {
    public EppTlsSettings {
        keyStoreType = defaultType(keyStoreType);
        trustStoreType = defaultType(trustStoreType);
        if (keyStore != null && (keyStorePassword == null || keyStorePassword.isBlank())) {
            throw new IllegalArgumentException(
                    "A key-store password is required when keyStore is configured");
        }
        if (trustStore != null && (trustStorePassword == null || trustStorePassword.isBlank())) {
            throw new IllegalArgumentException(
                    "A trust-store password is required when trustStore is configured");
        }
    }

    private static String defaultType(String value) {
        return value == null || value.isBlank() ? "PKCS12" : value.trim();
    }

    public boolean usesJvmDefaults() {
        return keyStore == null && trustStore == null;
    }
}
