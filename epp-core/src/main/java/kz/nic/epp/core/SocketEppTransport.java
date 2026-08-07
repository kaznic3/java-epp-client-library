package kz.nic.epp.core;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketAddress;
import java.time.Duration;

final class SocketEppTransport implements EppTransport {
    private final EppConnectionOptions options;
    private Socket socket;

    SocketEppTransport(EppConnectionOptions options) {
        this.options = options;
    }

    @Override
    public void open() throws IOException {
        if (isOpen()) {
            return;
        }
        Socket opened = createSocket(options);
        try {
            SocketAddress address = new InetSocketAddress(options.host(), options.port());
            opened.connect(address, millis(options.connectTimeout()));
            opened.setSoTimeout(millis(options.readTimeout()));
            if (opened instanceof SSLSocket sslSocket) {
                sslSocket.startHandshake();
            }
            socket = opened;
        } catch (IOException e) {
            try {
                opened.close();
            } catch (IOException closeException) {
                e.addSuppressed(closeException);
            }
            throw e;
        }
    }

    @Override
    public void send(byte[] xml) throws IOException {
        ensureOpen();
        EppFrameCodec.writeFrame(socket.getOutputStream(), xml, options.maxFrameSize());
    }

    @Override
    public byte[] receive() throws IOException {
        ensureOpen();
        return EppFrameCodec.readFrame(socket.getInputStream(), options.maxFrameSize());
    }

    @Override
    public boolean isOpen() {
        return socket != null && socket.isConnected() && !socket.isClosed();
    }

    @Override
    public void close() throws IOException {
        if (socket != null) {
            socket.close();
            socket = null;
        }
    }

    private Socket createSocket(EppConnectionOptions connectionOptions) throws IOException {
        if (!connectionOptions.tls()) {
            return new Socket();
        }
        try {
            SSLContext context = connectionOptions.sslContext() == null
                    ? SSLContext.getDefault() : connectionOptions.sslContext();
            SSLSocket sslSocket = (SSLSocket) context.getSocketFactory().createSocket();
            var parameters = sslSocket.getSSLParameters();
            parameters.setEndpointIdentificationAlgorithm("HTTPS");
            sslSocket.setSSLParameters(parameters);
            return sslSocket;
        } catch (Exception e) {
            throw new IOException("Unable to create TLS socket", e);
        }
    }

    private void ensureOpen() throws IOException {
        if (!isOpen()) {
            throw new IOException("EPP transport is not open");
        }
    }

    private static int millis(Duration duration) {
        long millis = duration.toMillis();
        if (millis > Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        return Math.max(1, (int) millis);
    }
}
