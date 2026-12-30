package app.authnix.security;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import app.authnix.model.OtpAlgorithm;

/**
 * Pure Java RFC 4226 HOTP generator.
 */
public final class HotpGenerator {
    private static final int[] DIGITS_POWER = {
            1, 10, 100, 1000, 10000, 100000, 1000000, 10000000, 100000000
    };

    private HotpGenerator() {
    }

    /**
     * Generates an HOTP code from a Base32 secret.
     */
    public static String generate(String secretBase32, long counter, int digits, OtpAlgorithm algorithm) {
        byte[] key = Base32Codec.decode(secretBase32);
        return generateFromKey(key, counter, digits, algorithm);
    }

    /**
     * Generates an HOTP code from raw key bytes.
     */
    public static String generateFromKey(byte[] key, long counter, int digits, OtpAlgorithm algorithm) {
        if (key == null || key.length == 0) {
            throw new IllegalArgumentException("OTP key must not be empty");
        }
        if (digits < 1 || digits > 8) {
            throw new IllegalArgumentException("Digits must be between 1 and 8");
        }
        OtpAlgorithm alg = algorithm == null ? OtpAlgorithm.SHA1 : algorithm;

        byte[] counterBytes = ByteBuffer.allocate(8).putLong(counter).array();
        byte[] hash;
        try {
            Mac mac = Mac.getInstance(alg.getJcaName());
            mac.init(new SecretKeySpec(key, alg.getJcaName()));
            hash = mac.doFinal(counterBytes);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC computation failed for " + alg.getJcaName(), e);
        }

        int offset = hash[hash.length - 1] & 0x0F;
        int binary = ((hash[offset] & 0x7F) << 24)
                | ((hash[offset + 1] & 0xFF) << 16)
                | ((hash[offset + 2] & 0xFF) << 8)
                | (hash[offset + 3] & 0xFF);

        int otp = binary % DIGITS_POWER[digits];
        StringBuilder sb = new StringBuilder(digits);
        String raw = Integer.toString(otp);
        for (int i = raw.length(); i < digits; i++) {
            sb.append('0');
        }
        sb.append(raw);
        return sb.toString();
    }
}
