package kz.nic.epp.core;

import javax.net.ssl.SSLContext;
import java.time.Duration;
import java.util.Objects;

public final class EppConnectionOptions {
    private final String host;
    private final int port;
    private final boolean tls;
    private final Duration connectTimeout;
    private final Duration readTimeout;
    private final int maxFrameSize;
    private final SSLContext sslContext;

    private EppConnectionOptions(Builder builder) {
        this.host = Objects.requireNonNull(builder.host, "host");
        this.port = builder.port;
        this.tls = builder.tls;
        this.connectTimeout = builder.connectTimeout;
        this.readTimeout = builder.readTimeout;
        this.maxFrameSize = builder.maxFrameSize;
        this.sslContext = builder.sslContext;
        if (host.isBlank()) {
            throw new IllegalArgumentException("host must not be blank");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("port must be between 1 and 65535");
        }
        if (connectTimeout.isNegative() || connectTimeout.isZero()
                || readTimeout.isNegative() || readTimeout.isZero()) {
            throw new IllegalArgumentException("timeouts must be positive");
        }
        if (maxFrameSize < 4) {
            throw new IllegalArgumentException("maxFrameSize must be at least 4");
        }
    }

    public static Builder builder(String host, int port) {
        return new Builder(host, port);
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

    public Duration connectTimeout() {
        return connectTimeout;
    }

    public Duration readTimeout() {
        return readTimeout;
    }

    public int maxFrameSize() {
        return maxFrameSize;
    }

    public SSLContext sslContext() {
        return sslContext;
    }

    public static final class Builder {
        private final String host;
        private final int port;
        private boolean tls;
        private Duration connectTimeout = Duration.ofSeconds(15);
        private Duration readTimeout = Duration.ofSeconds(60);
        private int maxFrameSize = 8 * 1024 * 1024;
        private SSLContext sslContext;

        private Builder(String host, int port) {
            this.host = host;
            this.port = port;
        }

        public Builder tls(boolean tls) {
            this.tls = tls;
            return this;
        }

        public Builder connectTimeout(Duration timeout) {
            this.connectTimeout = Objects.requireNonNull(timeout, "timeout");
            return this;
        }

        public Builder readTimeout(Duration timeout) {
            this.readTimeout = Objects.requireNonNull(timeout, "timeout");
            return this;
        }

        public Builder maxFrameSize(int maxFrameSize) {
            this.maxFrameSize = maxFrameSize;
            return this;
        }

        public Builder sslContext(SSLContext sslContext) {
            this.sslContext = sslContext;
            return this;
        }

        public EppConnectionOptions build() {
            return new EppConnectionOptions(this);
        }
    }
}
