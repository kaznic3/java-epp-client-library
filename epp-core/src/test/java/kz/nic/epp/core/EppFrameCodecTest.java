package kz.nic.epp.core;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EppFrameCodecTest {
    @Test
    void writesLengthIncludingHeaderInNetworkOrder() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        EppFrameCodec.writeFrame(output, "абв".getBytes(java.nio.charset.StandardCharsets.UTF_8), 100);
        byte[] bytes = output.toByteArray();
        int length = ByteBuffer.wrap(bytes, 0, 4).order(ByteOrder.BIG_ENDIAN).getInt();
        org.junit.jupiter.api.Assertions.assertEquals(bytes.length, length);
        assertArrayEquals("абв".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                EppFrameCodec.readFrame(new ByteArrayInputStream(bytes), 100));
    }

    @Test
    void rejectsInvalidAndOversizedFrames() {
        byte[] invalid = ByteBuffer.allocate(4).putInt(3).array();
        assertThrows(EppFrameException.class,
                () -> EppFrameCodec.readFrame(new ByteArrayInputStream(invalid), 100));
        assertThrows(EppFrameException.class,
                () -> EppFrameCodec.writeFrame(new ByteArrayOutputStream(), new byte[20], 10));
    }

    @Test
    void readsHeaderAndPayloadWithPartialReads() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] payload = "partial-РґР°С‚Р°".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        EppFrameCodec.writeFrame(output, payload, 100);
        InputStream partial = new FilterInputStream(new ByteArrayInputStream(output.toByteArray())) {
            @Override
            public int read(byte[] buffer, int offset, int length) throws java.io.IOException {
                return super.read(buffer, offset, Math.min(1, length));
            }
        };
        assertArrayEquals(payload, EppFrameCodec.readFrame(partial, 100));
    }

    @Test
    void rejectsEofInHeaderAndPayload() throws Exception {
        assertThrows(java.io.EOFException.class,
                () -> EppFrameCodec.readFrame(new ByteArrayInputStream(new byte[]{0, 0}), 100));
        assertThrows(java.io.EOFException.class,
                () -> EppFrameCodec.readFrame(new ByteArrayInputStream(new byte[]{0, 0, 0, 8, 1}), 100));
    }
}
