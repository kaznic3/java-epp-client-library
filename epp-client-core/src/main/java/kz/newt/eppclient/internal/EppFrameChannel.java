package kz.newt.eppclient.internal;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** Adapter from byte streams to RFC 5734 XML frames. The caller owns the streams. */
final class EppFrameChannel {
    private static final int HEADER_LENGTH = Integer.BYTES;
    private static final int MAX_FRAME_LENGTH = 16 * 1024 * 1024;

    /** Largest UTF-8 XML payload that fits into one frame together with its length header. */
    static final int MAX_PAYLOAD_LENGTH = MAX_FRAME_LENGTH - HEADER_LENGTH;

    private final DataInputStream input;
    private final DataOutputStream output;

    EppFrameChannel(InputStream input, OutputStream output) {
        this.input = new DataInputStream(Objects.requireNonNull(input, "input"));
        this.output = new DataOutputStream(Objects.requireNonNull(output, "output"));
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

    String read() throws IOException {
        try {
            int length = input.readInt();
            if (length < HEADER_LENGTH || length > MAX_FRAME_LENGTH) {
                throw new IOException("Invalid EPP frame length: " + length);
            }
            byte[] payload = new byte[length - HEADER_LENGTH];
            input.readFully(payload);
            return new String(payload, StandardCharsets.UTF_8);
        } catch (EOFException exception) {
            throw new IOException("EPP connection closed while reading a frame", exception);
        }
    }
}
