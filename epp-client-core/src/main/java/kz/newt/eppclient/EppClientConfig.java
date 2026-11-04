package kz.newt.eppclient;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;
import kz.newt.eppclient.profile.ProfilePreference;

/** Immutable connection settings supplied by the application. */
public final class EppClientConfig {
    private final String host;
    private final int port;
    private final boolean tls;
    private final boolean allowPlaintextForOte;
    private final Duration connectTimeout;
    private final Duration readTimeout;
    private final String login;
    private final String password;
    private final ProfilePreference profile;
    private final TlsConfig tlsConfig;

    private EppClientConfig(Builder builder) {
        host = requireText(builder.host, "host");
        if (builder.port < 1 || builder.port > 65_535)
            throw new IllegalArgumentException("Invalid port");
        port = builder.port;
        tls = builder.tls;
        allowPlaintextForOte = builder.allowPlaintextForOte;
        if (!tls && !allowPlaintextForOte)
            throw new IllegalArgumentException(
                    "Plaintext EPP is disabled; OT&E requires explicit allowPlaintextForOte=true"
                            + " (server.allowPlaintextForOte in the console configuration)");
        connectTimeout = positive(builder.connectTimeout, "connectTimeout");
        readTimeout = positive(builder.readTimeout, "readTimeout");
        login = builder.login == null ? "" : builder.login;
        password = builder.password == null ? "" : builder.password;
        profile = Objects.requireNonNull(builder.profile, "profile");
        tlsConfig = Objects.requireNonNull(builder.tlsConfig, "tlsConfig");
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Starts a copy with every setting preserved, for a credential or address change. */
    public Builder toBuilder() {
        return builder()
                .host(host)
                .port(port)
                .tls(tls)
                .allowPlaintextForOte(allowPlaintextForOte)
                .connectTimeout(connectTimeout)
                .readTimeout(readTimeout)
                .credentials(login, password)
                .profile(profile)
                .tlsConfig(tlsConfig);
    }

    public String host() {
        return host;
    }

    public int port() {
        return port;
    }

    public boolean tls() {
        return tls;
    }

    /** Explicit exception for an OT&amp;E endpoint that does not support TLS. */
    public boolean allowPlaintextForOte() {
        return allowPlaintextForOte;
    }

    public Duration connectTimeout() {
        return connectTimeout;
    }

    public Duration readTimeout() {
        return readTimeout;
    }

    public String login() {
        return login;
    }

    public String password() {
        return password;
    }

    public ProfilePreference profile() {
        return profile;
    }

    public TlsConfig tlsConfig() {
        return tlsConfig;
    }

    private static Duration positive(Duration value, String name) {
        Objects.requireNonNull(value, name);
        if (value.compareTo(Duration.ofMillis(1)) < 0
                || value.compareTo(Duration.ofMillis(Integer.MAX_VALUE)) > 0)
            throw new IllegalArgumentException(name + " must be between 1 and 2147483647 ms");
        return value;
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(name + " must not be blank");
        return value.trim();
    }

    public static final class Builder {
        private String host;
        private int port = 700;
        private boolean tls = true;
        private boolean allowPlaintextForOte;
        private Duration connectTimeout = Duration.ofSeconds(10);
        private Duration readTimeout = Duration.ofSeconds(30);
        private String login = "";
        private String password = "";
        private ProfilePreference profile = ProfilePreference.auto();
        private TlsConfig tlsConfig = TlsConfig.systemDefault();

        private Builder() {}

        public Builder host(String value) {
            host = value;
            return this;
        }

        public Builder port(int value) {
            port = value;
            return this;
        }

        public Builder tls(boolean value) {
            tls = value;
            return this;
        }

        /**
         * Sends credentials and EPP data without encryption; only for a known OT&amp;E endpoint.
         */
        public Builder allowPlaintextForOte(boolean value) {
            allowPlaintextForOte = value;
            return this;
        }

        public Builder connectTimeout(Duration value) {
            connectTimeout = value;
            return this;
        }

        public Builder readTimeout(Duration value) {
            readTimeout = value;
            return this;
        }

        public Builder credentials(String clientId, String secret) {
            login = clientId;
            password = secret;
            return this;
        }

        public Builder profile(ProfilePreference value) {
            profile = value;
            return this;
        }

        public Builder tlsConfig(TlsConfig value) {
            tlsConfig = value;
            return this;
        }

        public EppClientConfig build() {
            return new EppClientConfig(this);
        }
    }

    /**
     * Optional JSSE stores; null paths mean system defaults.
     *
     * @param keyStore Client identity key store path; null uses the JSSE default.
     * @param keyStorePassword Password for the client identity key store.
     * @param keyStoreType Client identity key store format, such as PKCS12.
     * @param trustStore Trust store path; null uses the JSSE default.
     * @param trustStorePassword Password for the trust store.
     * @param trustStoreType Trust store format, such as PKCS12.
     * @param verifyHostname Whether TLS hostname verification is enabled; this setting must be
     *     true.
     */
    public record TlsConfig(
            Path keyStore,
            String keyStorePassword,
            String keyStoreType,
            Path trustStore,
            String trustStorePassword,
            String trustStoreType,
            boolean verifyHostname) {
        public TlsConfig {
            if (!verifyHostname)
                throw new IllegalArgumentException("tls.verifyHostname must be true");
            keyStorePassword = keyStorePassword == null ? "" : keyStorePassword;
            keyStoreType = keyStoreType == null || keyStoreType.isBlank() ? "PKCS12" : keyStoreType;
            trustStorePassword = trustStorePassword == null ? "" : trustStorePassword;
            trustStoreType =
                    trustStoreType == null || trustStoreType.isBlank() ? "PKCS12" : trustStoreType;
        }

        public static TlsConfig systemDefault() {
            return new TlsConfig(null, "", "PKCS12", null, "", "PKCS12", true);
        }

        @Override
        public String toString() {
            return "TlsConfig[keyStore="
                    + keyStore
                    + ", keyStorePassword=***, keyStoreType="
                    + keyStoreType
                    + ", trustStore="
                    + trustStore
                    + ", trustStorePassword=***, trustStoreType="
                    + trustStoreType
                    + ", verifyHostname="
                    + verifyHostname
                    + "]";
        }
    }
}
