package kz.kaznic.eppclient;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;
import kz.kaznic.eppclient.profile.Profile;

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
    private final Profile profile;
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
                            + " (Builder.allowPlaintextForOte(true), or"
                            + " server.allowPlaintextForOte=true in the .properties profile)");
        connectTimeout = positive(builder.connectTimeout, "connectTimeout");
        readTimeout = positive(builder.readTimeout, "readTimeout");
        login = builder.login == null ? "" : builder.login;
        password = builder.password == null ? "" : builder.password;
        profile = builder.profile;
        tlsConfig = Objects.requireNonNull(builder.tlsConfig, "tlsConfig");
    }

    /**
     * Starts a configuration with defaults: port 700, TLS on, 10 s connect and 30 s read timeouts,
     * system TLS stores and no profile (a session requires one).
     *
     * @return new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Starts a copy with every setting preserved, for a credential or address change.
     *
     * @return builder initialized from this configuration
     */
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

    /**
     * Returns the EPP server host name.
     *
     * @return trimmed, nonblank host name
     */
    public String host() {
        return host;
    }

    /**
     * Returns the EPP server TCP port.
     *
     * @return port from 1 to 65535
     */
    public int port() {
        return port;
    }

    /**
     * Indicates whether the connection uses TLS.
     *
     * @return true for TLS; false only together with {@link #allowPlaintextForOte()}
     */
    public boolean tls() {
        return tls;
    }

    /**
     * Explicit exception for an OT&amp;E endpoint that does not support TLS.
     *
     * @return true when plaintext EPP was explicitly allowed
     */
    public boolean allowPlaintextForOte() {
        return allowPlaintextForOte;
    }

    /**
     * Returns the TCP connect timeout.
     *
     * @return timeout between 1 ms and {@link Integer#MAX_VALUE} ms
     */
    public Duration connectTimeout() {
        return connectTimeout;
    }

    /**
     * Returns the read timeout: the longest wait for one complete response frame, the greeting
     * included, counted from the start of the read rather than per socket read.
     *
     * @return timeout between 1 ms and {@link Integer#MAX_VALUE} ms
     */
    public Duration readTimeout() {
        return readTimeout;
    }

    /**
     * Returns the registrar client identifier.
     *
     * @return login, or an empty string when none was configured
     */
    public String login() {
        return login;
    }

    /**
     * Returns the registrar password. Sensitive: keep it out of logs and diagnostics.
     *
     * @return password, or an empty string when none was configured
     */
    public String password() {
        return password;
    }

    /**
     * Returns the profile the application pinned for its sessions.
     *
     * @return profile, or null when none was set; sessions require one
     */
    public Profile profile() {
        return profile;
    }

    /**
     * Returns the key and trust store settings used for TLS.
     *
     * @return non-null TLS store settings
     */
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

    /** The EPP port assigned by IANA for RFC 5734 (EPP over TCP). */
    public static final int DEFAULT_PORT = 700;

    /** Mutable builder; {@link #build()} validates the settings and creates the configuration. */
    public static final class Builder {
        private String host;
        private int port = DEFAULT_PORT;
        private boolean tls = true;
        private boolean allowPlaintextForOte;
        private Duration connectTimeout = Duration.ofSeconds(10);
        private Duration readTimeout = Duration.ofSeconds(30);
        private String login = "";
        private String password = "";
        private Profile profile;
        private TlsConfig tlsConfig = TlsConfig.systemDefault();

        private Builder() {}

        /**
         * Sets the EPP server host name.
         *
         * @param value nonblank host name; surrounding whitespace is trimmed by build()
         * @return this builder
         */
        public Builder host(String value) {
            host = value;
            return this;
        }

        /**
         * Sets the EPP server TCP port.
         *
         * @param value port from 1 to 65535
         * @return this builder
         */
        public Builder port(int value) {
            port = value;
            return this;
        }

        /**
         * Selects TLS or plaintext; plaintext also requires {@link #allowPlaintextForOte(boolean)}.
         *
         * @param value true for TLS
         * @return this builder
         */
        public Builder tls(boolean value) {
            tls = value;
            return this;
        }

        /**
         * Sends credentials and EPP data without encryption; only for a known OT&amp;E endpoint.
         *
         * @param value true to permit a plaintext connection
         * @return this builder
         */
        public Builder allowPlaintextForOte(boolean value) {
            allowPlaintextForOte = value;
            return this;
        }

        /**
         * Sets the TCP connect timeout.
         *
         * @param value non-null timeout between 1 ms and {@link Integer#MAX_VALUE} ms
         * @return this builder
         */
        public Builder connectTimeout(Duration value) {
            connectTimeout = value;
            return this;
        }

        /**
         * Sets the longest wait for one complete response frame, the greeting included.
         *
         * @param value non-null timeout between 1 ms and {@link Integer#MAX_VALUE} ms
         * @return this builder
         */
        public Builder readTimeout(Duration value) {
            readTimeout = value;
            return this;
        }

        /**
         * Sets the registrar credentials used by login.
         *
         * @param clientId registrar client identifier; null is stored as an empty string
         * @param secret registrar password, sensitive; null is stored as an empty string
         * @return this builder
         */
        public Builder credentials(String clientId, String secret) {
            login = clientId;
            password = secret;
            return this;
        }

        /**
         * Pins the profile used by sessions, usually a new instance of a profile module's class
         * such as {@code new kz.kaznic.eppclient.profile.v1.Profile()}. A profile version setting
         * (v1) from a settings file is resolved with {@link
         * kz.kaznic.eppclient.profile.ProfileRegistry#find(String)}.
         *
         * @param value profile; null leaves the profile unset, which sessions refuse
         * @return this builder
         */
        public Builder profile(Profile value) {
            profile = value;
            return this;
        }

        /**
         * Sets key and trust store settings for TLS.
         *
         * @param value non-null TLS store settings
         * @return this builder
         */
        public Builder tlsConfig(TlsConfig value) {
            tlsConfig = value;
            return this;
        }

        /**
         * Validates the settings and creates an immutable configuration.
         *
         * @return connection settings
         * @throws IllegalArgumentException if the host is blank, the port or a timeout is out of
         *     range, or plaintext is requested without the OT&amp;E exception
         * @throws NullPointerException if a timeout or the TLS settings are null
         */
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
        /**
         * Replaces null passwords with empty strings and blank store types with PKCS12.
         *
         * @throws IllegalArgumentException if hostname verification is disabled
         */
        public TlsConfig {
            if (!verifyHostname)
                throw new IllegalArgumentException("tls.verifyHostname must be true");
            keyStorePassword = keyStorePassword == null ? "" : keyStorePassword;
            keyStoreType = keyStoreType == null || keyStoreType.isBlank() ? "PKCS12" : keyStoreType;
            trustStorePassword = trustStorePassword == null ? "" : trustStorePassword;
            trustStoreType =
                    trustStoreType == null || trustStoreType.isBlank() ? "PKCS12" : trustStoreType;
        }

        /**
         * Uses the JSSE default key and trust stores with hostname verification.
         *
         * @return settings without explicit stores
         */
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
