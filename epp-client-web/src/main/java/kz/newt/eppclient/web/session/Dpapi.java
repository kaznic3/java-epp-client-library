package kz.newt.eppclient.web.session;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Windows Data Protection API ({@code CryptProtectData}/{@code CryptUnprotectData}) through the FFM
 * API: data protected here can only be read back by the same Windows user, usually on the same
 * computer. Elsewhere (other platforms, 32-bit JVMs, native access denied) {@link #available()} is
 * false and the callers keep the values as they are.
 */
final class Dpapi {
    /** Never show a DPAPI prompt; this runs from a local web server without a console. */
    private static final int CRYPTPROTECT_UI_FORBIDDEN = 0x1;

    /** DATA_BLOB on 64-bit Windows: DWORD cbData, 4 bytes of padding, BYTE* pbData. */
    private static final long BLOB_SIZE = 16;

    private static final long BLOB_DATA = 8;

    /** Application-specific secondary entropy; changing it makes saved values unreadable. */
    private static final byte[] ENTROPY =
            "kz.newt.eppclient/accounts.sqlite".getBytes(StandardCharsets.UTF_8);

    private static final Functions FUNCTIONS = load();

    private record Functions(MethodHandle protect, MethodHandle unprotect, MethodHandle free) {}

    private Dpapi() {}

    /** True on 64-bit Windows when crypt32.dll could be linked. */
    static boolean available() {
        return FUNCTIONS != null;
    }

    /**
     * Encrypts {@code data} for the current Windows user.
     *
     * @throws IllegalStateException if DPAPI is unavailable or the call fails
     */
    static byte[] protect(byte[] data) {
        return call(true, data);
    }

    /**
     * Decrypts data from {@link #protect(byte[])}.
     *
     * @throws IllegalStateException if DPAPI is unavailable or the data belongs to another user or
     *     computer
     */
    static byte[] unprotect(byte[] data) {
        return call(false, data);
    }

    private static byte[] call(boolean protect, byte[] data) {
        Functions functions = FUNCTIONS;
        if (functions == null) throw new IllegalStateException("DPAPI недоступен");
        String name = protect ? "CryptProtectData" : "CryptUnprotectData";
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment input = blob(arena, data);
            MemorySegment entropy = blob(arena, ENTROPY);
            MemorySegment output = arena.allocate(BLOB_SIZE, 8);
            MethodHandle function = protect ? functions.protect() : functions.unprotect();
            int ok =
                    (int)
                            function.invokeExact(
                                    input,
                                    MemorySegment.NULL,
                                    entropy,
                                    MemorySegment.NULL,
                                    MemorySegment.NULL,
                                    CRYPTPROTECT_UI_FORBIDDEN,
                                    output);
            if (ok == 0) throw new IllegalStateException(name + " failed");
            int size = output.get(ValueLayout.JAVA_INT, 0);
            MemorySegment result = output.get(ValueLayout.ADDRESS, BLOB_DATA).reinterpret(size);
            try {
                return result.toArray(ValueLayout.JAVA_BYTE);
            } finally {
                // Plaintext from CryptUnprotectData must not linger in the freed heap block.
                result.fill((byte) 0);
                MemorySegment ignored = (MemorySegment) functions.free().invokeExact(result);
            }
        } catch (IllegalStateException exception) {
            throw exception;
        } catch (Throwable exception) {
            throw new IllegalStateException(name + " failed: " + exception, exception);
        }
    }

    private static MemorySegment blob(Arena arena, byte[] data) {
        MemorySegment bytes = arena.allocate(Math.max(1, data.length));
        MemorySegment.copy(data, 0, bytes, ValueLayout.JAVA_BYTE, 0, data.length);
        MemorySegment blob = arena.allocate(BLOB_SIZE, 8);
        blob.set(ValueLayout.JAVA_INT, 0, data.length);
        blob.set(ValueLayout.ADDRESS, BLOB_DATA, bytes);
        return blob;
    }

    private static Functions load() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (!os.startsWith("windows") || ValueLayout.ADDRESS.byteSize() != 8) return null;
        try {
            Linker linker = Linker.nativeLinker();
            SymbolLookup crypt32 = SymbolLookup.libraryLookup("crypt32", Arena.global());
            SymbolLookup kernel32 = SymbolLookup.libraryLookup("kernel32", Arena.global());
            FunctionDescriptor crypt =
                    FunctionDescriptor.of(
                            ValueLayout.JAVA_INT,
                            ValueLayout.ADDRESS,
                            ValueLayout.ADDRESS,
                            ValueLayout.ADDRESS,
                            ValueLayout.ADDRESS,
                            ValueLayout.ADDRESS,
                            ValueLayout.JAVA_INT,
                            ValueLayout.ADDRESS);
            return new Functions(
                    linker.downcallHandle(crypt32.findOrThrow("CryptProtectData"), crypt),
                    linker.downcallHandle(crypt32.findOrThrow("CryptUnprotectData"), crypt),
                    linker.downcallHandle(
                            kernel32.findOrThrow("LocalFree"),
                            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS)));
        } catch (RuntimeException | LinkageError unavailable) {
            // Native access denied or the libraries are missing: values stay unencrypted.
            return null;
        }
    }
}
