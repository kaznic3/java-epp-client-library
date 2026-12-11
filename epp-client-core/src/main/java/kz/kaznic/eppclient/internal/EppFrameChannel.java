package kz.kaznic.eppclient.internal;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;

/**
 * Adapter from byte streams to RFC 5734 XML frames. The caller owns the streams. A channel built
 * over a socket also bounds the time for a whole response frame: SO_TIMEOUT alone restarts on every
 * read, so a peer sending one byte at a time could hold a read for as long as it likes.
 */
final class EppFrameChannel {
    private static final int HEADER_LENGTH = Integer.BYTES;
    private static final int MAX_FRAME_LENGTH = 16 * 1024 * 1024;

    /** Largest UTF-8 XML payload that fits into one frame together with its length header. */
    static final int MAX_PAYLOAD_LENGTH = MAX_FRAME_LENGTH - HEADER_LENGTH;

    private final InputStream input;
    private final DataOutputStream output;

    /** Socket whose SO_TIMEOUT is lowered to the time left before each read; null for streams. */
    private final Socket socket;

    /** Longest time for one complete response frame; used only together with {@link #socket}. */
    private final Duration frameTimeout;

    /**
     * Channel over plain streams. Each read is bounded only by whatever timeout the stream has.
     *
     * @param input stream the frames are read from
     * @param output stream the frames are written to
     */
    EppFrameChannel(InputStream input, OutputStream output) {
        this.input = Objects.requireNonNull(input, "input");
        this.output = new DataOutputStream(Objects.requireNonNull(output, "output"));
        this.socket = null;
        this.frameTimeout = null;
    }

    /**
     * Channel over a connected socket. Each response frame, length header included, must arrive
     * within {@code frameTimeout} of the start of the read. The socket's SO_TIMEOUT is restored
     * after a frame was read.
     *
     * @param socket connected socket; the caller keeps ownership and closes it
     * @param frameTimeout longest time for one complete response frame, at least 1 ms
     * @throws IOException if the socket streams cannot be opened
     * @throws IllegalArgumentException if frameTimeout is shorter than 1 ms
     */
    EppFrameChannel(Socket socket, Duration frameTimeout) throws IOException {
        this.socket = Objects.requireNonNull(socket, "socket");
        Objects.requireNonNull(frameTimeout, "frameTimeout");
        if (frameTimeout.compareTo(Duration.ofMillis(1)) < 0)
            throw new IllegalArgumentException("frameTimeout must be at least 1 ms");
        this.frameTimeout = frameTimeout;
        this.input = new BufferedInputStream(socket.getInputStream());
        this.output = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
    }

    String exchange(String xml) throws IOException {
        write(xml);
        return read();
    }

    void write(String xml) throws IOException {
        byte[] payload = xml.getBytes(StandardCharsets.UTF_8);
        if (payload.length > MAX_PAYLOAD_LENGTH) {
            throw new IOException("EPP frame is too large");
        }
        output.writeInt(payload.length + HEADER_LENGTH);
        output.write(payload);
        output.flush();
    }

    /**
     * Reads one frame.
     *
     * @return frame payload as UTF-8 text
     * @throws SocketTimeoutException if a socket channel's frame did not arrive in time; the stream
     *     position is then unknown and the connection must be closed
     * @throws IOException if reading fails, the peer closes the connection or the length is invalid
     */
    String read() throws IOException {
        if (socket == null) return readFrame(0);
        int perRead = socket.getSoTimeout();
        String frame = readFrame(System.nanoTime() + frameTimeout.toNanos());
        socket.setSoTimeout(perRead);
        return frame;
    }

    private String readFrame(long deadline) throws IOException {
        try {
            byte[] header = new byte[HEADER_LENGTH];
            readFully(header, deadline);
            int length = ByteBuffer.wrap(header).getInt();
            if (length < HEADER_LENGTH || length > MAX_FRAME_LENGTH) {
                throw new IOException("Invalid EPP frame length: " + length);
            }
            byte[] payload = new byte[length - HEADER_LENGTH];
            readFully(payload, deadline);
            return new String(payload, StandardCharsets.UTF_8);
        } catch (EOFException exception) {
            throw new IOException("EPP connection closed while reading a frame", exception);
        }
    }

    /** Fills the buffer; with a socket, every read may block only until the frame deadline. */
    private void readFully(byte[] buffer, long deadline) throws IOException {
        int offset = 0;
        while (offset < buffer.length) {
            if (socket != null) socket.setSoTimeout(remainingMillis(deadline));
            int count = input.read(buffer, offset, buffer.length - offset);
            if (count < 0) throw new EOFException();
            offset += count;
        }
    }

    /** Time left until the deadline, rounded up: SO_TIMEOUT 0 would mean no limit at all. */
    private int remainingMillis(long deadline) throws SocketTimeoutException {
        long left = deadline - System.nanoTime();
        if (left <= 0)
            throw new SocketTimeoutException(
                    "EPP frame not received within " + frameTimeout.toMillis() + " ms");
        long millis = (left + 999_999) / 1_000_000;
        return (int) Math.min(millis, Integer.MAX_VALUE);
    }
}
