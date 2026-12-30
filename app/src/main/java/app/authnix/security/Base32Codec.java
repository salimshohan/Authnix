package app.authnix.security;

import java.io.ByteArrayOutputStream;
import java.util.Locale;

/**
 * Pure Java RFC 4648 Base32 encoder and decoder with whitespace/case tolerance.
 */
public final class Base32Codec {
    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final int[] DECODE_TABLE = new int[128];

    static {
        for (int i = 0; i < DECODE_TABLE.length; i++) {
            DECODE_TABLE[i] = -1;
        }
        for (int i = 0; i < ALPHABET.length(); i++) {
            DECODE_TABLE[ALPHABET.charAt(i)] = i;
        }
    }

    private Base32Codec() {
    }

    /**
     * Normalizes a Base32 string by removing whitespace, hyphens, and trailing padding.
     */
    public static String normalize(String input) {
        if (input == null) {
            return "";
        }
        String cleaned = input.replaceAll("[\\s-]+", "").toUpperCase(Locale.ROOT);
        int end = cleaned.length();
        while (end > 0 && cleaned.charAt(end - 1) == '=') {
            end--;
        }
        return cleaned.substring(0, end);
    }

    /**
     * Checks whether the provided string is a non-empty valid Base32 secret.
     */
    public static boolean isValid(String input) {
        String normalized = normalize(input);
        if (normalized.isEmpty()) {
            return false;
        }
        for (int i = 0; i < normalized.length(); i++) {
            char c = normalized.charAt(i);
            if (c >= 128 || DECODE_TABLE[c] < 0) {
                return false;
            }
        }
        return true;
    }

    /**
     * Decodes an RFC 4648 Base32 string into raw bytes.
     *
     * @throws IllegalArgumentException if input is empty or contains invalid characters.
     */
    public static byte[] decode(String input) {
        String normalized = normalize(input);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Base32 input is empty");
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream((normalized.length() * 5) / 8);
        int buffer = 0;
        int bitsLeft = 0;

        for (int i = 0; i < normalized.length(); i++) {
            char c = normalized.charAt(i);
            if (c >= 128 || DECODE_TABLE[c] < 0) {
                throw new IllegalArgumentException("Invalid Base32 character: " + c);
            }
            buffer = (buffer << 5) | DECODE_TABLE[c];
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                out.write((buffer >> (bitsLeft - 8)) & 0xFF);
                bitsLeft -= 8;
            }
        }

        return out.toByteArray();
    }

    /**
     * Encodes raw bytes into unpadded uppercase RFC 4648 Base32.
     */
    public static String encode(byte[] data) {
        return encode(data, false);
    }

    /**
     * Encodes raw bytes into uppercase RFC 4648 Base32 with optional '=' padding.
     */
    public static String encode(byte[] data, boolean pad) {
        if (data == null || data.length == 0) {
            return "";
        }
        StringBuilder result = new StringBuilder((data.length * 8 + 4) / 5);
        int buffer = 0;
        int bitsLeft = 0;

        for (byte b : data) {
            buffer = (buffer << 8) | (b & 0xFF);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                result.append(ALPHABET.charAt((buffer >> (bitsLeft - 5)) & 0x1F));
                bitsLeft -= 5;
            }
        }
        if (bitsLeft > 0) {
            result.append(ALPHABET.charAt((buffer << (5 - bitsLeft)) & 0x1F));
        }
        if (pad) {
            while (result.length() % 8 != 0) {
                result.append('=');
            }
        }
        return result.toString();
    }
}
