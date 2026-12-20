package io.quietstack.sb4.source;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * Byte-level helpers shared by the loader: text detection and lenient decoding. A legacy tree can contain
 * Latin-1 {@code .properties}, UTF-16 files written by Windows editors or a stray binary with a source-like
 * name; the scanner must degrade to "no findings in that file", never abort the whole scan.
 */
public final class TextFiles {
    private static final int PROBE_BYTES = 4096;
    /** Share of a byte lane (odd or even indexes) that must be zero before BOM-less UTF-16 is assumed. */
    private static final double UTF16_ZERO_RATIO = 0.9;

    private TextFiles() {
    }

    /** True when the leading bytes belong to a text file: a UTF-8/UTF-16 BOM, ASCII-range UTF-16, or no NUL byte at all. */
    public static boolean looksLikeText(byte[] head) {
        if (hasUtf16Bom(head) || hasUtf8Bom(head)) {
            return true;
        }
        boolean zero = false;
        for (byte b : head) {
            if (b == 0) {
                zero = true;
                break;
            }
        }
        return !zero || utf16WithoutBom(head) != null;
    }

    /**
     * Decodes bytes as text without ever throwing: UTF-16 when a byte-order mark (or an ASCII-heavy zero
     * pattern) says so, UTF-8 otherwise. Malformed UTF-8 becomes U+FFFD, so ASCII keys, tags and code survive
     * untouched in a Latin-1 or Windows-1252 file.
     */
    public static String decode(byte[] bytes) {
        if (hasUtf16Bom(bytes)) {
            return new String(bytes, StandardCharsets.UTF_16);
        }
        Charset utf16 = bytes.length <= PROBE_BYTES ? utf16WithoutBom(bytes) : utf16WithoutBom(java.util.Arrays.copyOf(bytes, PROBE_BYTES));
        if (utf16 != null) {
            return new String(bytes, utf16);
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

    /**
     * UTF-16 charset for content without a byte-order mark: source, XML, YAML and Dockerfiles are ASCII-heavy, so in
     * UTF-16LE nearly every odd byte (the high byte of an ASCII unit) is zero and in UTF-16BE nearly every even byte.
     * Null when the zero pattern does not fit either lane (true binaries, all-zero files).
     */
    static Charset utf16WithoutBom(byte[] head) {
        if (head.length < 8) {
            return null;
        }
        int pairs = head.length / 2;
        int oddZero = 0;
        int evenZero = 0;
        for (int i = 0; i < pairs * 2; i++) {
            if (head[i] == 0) {
                if (i % 2 == 1) {
                    oddZero++;
                } else {
                    evenZero++;
                }
            }
        }
        if (oddZero >= pairs * UTF16_ZERO_RATIO && evenZero < pairs * 0.5) {
            return StandardCharsets.UTF_16LE;
        }
        if (evenZero >= pairs * UTF16_ZERO_RATIO && oddZero < pairs * 0.5) {
            return StandardCharsets.UTF_16BE;
        }
        return null;
    }

    private static boolean hasUtf8Bom(byte[] bytes) {
        return bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF && (bytes[1] & 0xFF) == 0xBB && (bytes[2] & 0xFF) == 0xBF;
    }

    private static boolean hasUtf16Bom(byte[] bytes) {
        return bytes.length >= 2 && (((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xFE)
                || ((bytes[0] & 0xFF) == 0xFE && (bytes[1] & 0xFF) == 0xFF));
    }
}
