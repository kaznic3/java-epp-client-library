package kz.kaznic.eppclient.internal;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** RFC 5734 framing and the whole-frame read deadline. */
class EppFrameChannelTest {
    private static final String XML = "<epp xmlns=\"urn:ietf:params:xml:ns:epp-1.0\"/>";

    private final List<AutoCloseable> resources = new ArrayList<>();
    private final List<Thread> peers = new ArrayList<>();

    @FunctionalInterface
    interface Peer {
        void serve(OutputStream output) throws Exception;
    }

    @AfterEach
    void closeResources() throws Exception {
        for (AutoCloseable resource : resources) resource.close();
        for (Thread peer : peers) peer.join(5_000);
    }

    static byte[] frame(String xml) {
        byte[] payload = xml.getBytes(StandardCharsets.UTF_8);
        return ByteBuffer.allocate(payload.length + 4)
                .putInt(payload.length + 4)
                .put(payload)
                .array();
    }

    /** Connects to a one-connection loopback server that runs {@code peer}. */
    private Socket connect(Peer peer) throws IOException {
        ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        resources.add(listener);
        Thread thread =
                Thread.ofVirtual()
                        .start(
                                () -> {
                                    try (Socket accepted = listener.accept()) {
                                        peer.serve(accepted.getOutputStream());
                                        // Keep the connection open until the client hangs up.
                                        while (accepted.getInputStream().read() >= 0) {
                                            // drain
                                        }
                                    } catch (Exception ignored) {
                                        // the client closed the connection; the test is over
                                    }
                                });
        peers.add(thread);
        Socket client = new Socket(InetAddress.getLoopbackAddress(), listener.getLocalPort());
        resources.add(client);
        return client;
    }

    @Test
    void streamChannelWritesAndReadsLengthPrefixedFrames() throws IOException {
        ByteArrayOutputStream written = new ByteArrayOutputStream();
        EppFrameChannel channel =
                new EppFrameChannel(new ByteArrayInputStream(frame(XML)), written);

        channel.write(XML);

        assertArrayEquals(frame(XML), written.toByteArray());
        assertEquals(XML, channel.read());
    }

    @Test
    void invalidFrameLengthIsRejected() {
        EppFrameChannel channel =
                new EppFrameChannel(
                        new ByteArrayInputStream(new byte[] {0, 0, 0, 3}),
                        new ByteArrayOutputStream());

        IOException failure = assertThrows(IOException.class, channel::read);

        assertEquals("Invalid EPP frame length: 3", failure.getMessage());
    }

    @Test
    void oversizedFrameLengthIsRejected() {
        byte[] header = ByteBuffer.allocate(4).putInt(16 * 1024 * 1024 + 1).array();
        EppFrameChannel channel =
                new EppFrameChannel(new ByteArrayInputStream(header), new ByteArrayOutputStream());

        IOException failure = assertThrows(IOException.class, channel::read);

        assertTrue(failure.getMessage().startsWith("Invalid EPP frame length"));
    }

    @Test
    void oversizedPayloadIsRefusedBeforeAnythingIsSent() {
        ByteArrayOutputStream written = new ByteArrayOutputStream();
        EppFrameChannel channel =
                new EppFrameChannel(new ByteArrayInputStream(new byte[0]), written);
        String huge = "x".repeat(EppFrameChannel.MAX_PAYLOAD_LENGTH + 1);

        IOException failure = assertThrows(IOException.class, () -> channel.write(huge));

        assertEquals("EPP frame is too large", failure.getMessage());
        assertEquals(0, written.size());
    }

    @Test
    void truncatedFrameReportsTheClosedConnection() {
        byte[] whole = frame(XML);
        EppFrameChannel channel =
                new EppFrameChannel(
                        new ByteArrayInputStream(Arrays.copyOf(whole, whole.length - 5)),
                        new ByteArrayOutputStream());

        IOException failure = assertThrows(IOException.class, channel::read);

        assertEquals("EPP connection closed while reading a frame", failure.getMessage());
    }

    @Test
    void socketChannelReadsAFrameAndRestoresTheReadTimeout() throws IOException {
        Socket connection = connect(output -> output.write(frame(XML)));
        connection.setSoTimeout(4_000);
        EppFrameChannel channel = new EppFrameChannel(connection, Duration.ofSeconds(5));

        assertEquals(XML, channel.read());
        assertEquals(4_000, connection.getSoTimeout());
    }

    @Test
    void slowFrameWithinTheDeadlineIsRead() throws IOException {
        byte[] data = frame(XML);
        Socket connection =
                connect(
                        output -> {
                            for (int start = 0; start < data.length; start += 16) {
                                output.write(data, start, Math.min(16, data.length - start));
                                output.flush();
                                Thread.sleep(20);
                            }
                        });
        connection.setSoTimeout(5_000);
        EppFrameChannel channel = new EppFrameChannel(connection, Duration.ofSeconds(10));

        assertEquals(XML, channel.read());
    }

    @Test
    void tricklingPeerCannotStretchAFrameBeyondTheDeadline() throws IOException {
        Socket connection =
                connect(
                        output -> {
                            // Announces 1000 bytes and sends one every 50 ms: each read alone stays
                            // well inside SO_TIMEOUT, the whole frame would need 50 s.
                            output.write(ByteBuffer.allocate(4).putInt(1_000 + 4).array());
                            for (int i = 0; i < 1_000; i++) {
                                output.write('x');
                                output.flush();
                                Thread.sleep(50);
                            }
                        });
        connection.setSoTimeout(500);
        EppFrameChannel channel = new EppFrameChannel(connection, Duration.ofMillis(500));
        long started = System.nanoTime();

        // Either the deadline check or the lowered SO_TIMEOUT of the last read fires first.
        assertThrows(SocketTimeoutException.class, channel::read);

        long elapsedMillis = (System.nanoTime() - started) / 1_000_000;
        assertTrue(elapsedMillis < 5_000, "frame read took " + elapsedMillis + " ms");
    }

    @Test
    void silentPeerTimesOutAtTheFrameDeadline() throws IOException {
        Socket connection = connect(output -> {});
        connection.setSoTimeout(60_000);
        EppFrameChannel channel = new EppFrameChannel(connection, Duration.ofMillis(300));
        long started = System.nanoTime();

        assertThrows(SocketTimeoutException.class, channel::read);

        assertTrue(System.nanoTime() - started < Duration.ofSeconds(10).toNanos());
    }

    @Test
    void frameTimeoutMustBePositive() throws IOException {
        Socket connection = connect(output -> {});

        assertThrows(
                IllegalArgumentException.class,
                () -> new EppFrameChannel(connection, Duration.ZERO));
    }
}
