package kz.nic.epp.core;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public final class EppFrameCodec {
    public static final int HEADER_SIZE = Integer.BYTES;

    private EppFrameCodec() {
    }

    public static void writeFrame(OutputStream output, byte[] xml, int maxFrameSize)
            throws IOException {
        if (xml == null || xml.length == 0) {
            throw new EppFrameException("EPP XML payload must not be empty");
        }
        long totalLength = (long) HEADER_SIZE + xml.length;
        if (totalLength > maxFrameSize || totalLength > Integer.MAX_VALUE) {
            throw new EppFrameException("EPP frame exceeds configured maximum: " + totalLength);
        }
        byte[] header = ByteBuffer.allocate(HEADER_SIZE)
                .order(ByteOrder.BIG_ENDIAN)
                .putInt((int) totalLength)
                .array();
        output.write(header);
        output.write(xml);
        output.flush();
    }

    public static byte[] readFrame(InputStream input, int maxFrameSize) throws IOException {
        byte[] header = input.readNBytes(HEADER_SIZE);
        if (header.length == 0) {
            throw new EOFException("EPP connection closed while waiting for a frame");
        }
        if (header.length != HEADER_SIZE) {
            throw new EOFException("EPP connection closed in the frame header");
        }
        int totalLength = ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN).getInt();
        if (totalLength < HEADER_SIZE) {
            throw new EppFrameException("Invalid EPP frame length: " + totalLength);
        }
        if (totalLength > maxFrameSize) {
            throw new EppFrameException("EPP frame exceeds configured maximum: " + totalLength);
        }
        int payloadLength = totalLength - HEADER_SIZE;
        byte[] payload = input.readNBytes(payloadLength);
        if (payload.length != payloadLength) {
            throw new EOFException("EPP connection closed in the XML payload");
        }
        return payload;
    }
}
