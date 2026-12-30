package app.authnix.security;

import app.authnix.model.OtpAlgorithm;

/**
 * Pure Java RFC 6238 TOTP generator and countdown helpers.
 */
public final class TotpGenerator {
    private TotpGenerator() {
    }

    /**
     * Generates a TOTP code from a Base32 secret at the given Unix epoch time in seconds.
     */
    public static String generate(String secretBase32, long epochSeconds, int periodSeconds, int digits, OtpAlgorithm algorithm) {
        byte[] key = Base32Codec.decode(secretBase32);
        return generateFromKey(key, epochSeconds, periodSeconds, digits, algorithm);
    }

    /**
     * Generates a TOTP code from raw key bytes at the given Unix epoch time in seconds.
     */
    public static String generateFromKey(byte[] key, long epochSeconds, int periodSeconds, int digits, OtpAlgorithm algorithm) {
        int period = periodSeconds <= 0 ? 30 : periodSeconds;
        long timeStep = Math.floorDiv(epochSeconds, period);
        return HotpGenerator.generateFromKey(key, timeStep, digits, algorithm);
    }

    /**
     * Returns the remaining whole seconds in the current TOTP window (1..period).
     */
    public static int getRemainingSeconds(long epochSeconds, int periodSeconds) {
        int period = periodSeconds <= 0 ? 30 : periodSeconds;
        long elapsed = Math.floorMod(epochSeconds, period);
        return (int) (period - elapsed);
    }

    /**
     * Returns smooth remaining progress in the range [0.0f, 1.0f] for circular ring animation.
     */
    public static float getRemainingProgress(long epochMillis, int periodSeconds) {
        int period = periodSeconds <= 0 ? 30 : periodSeconds;
        long periodMillis = period * 1000L;
        long elapsed = Math.floorMod(epochMillis, periodMillis);
        return (float) (periodMillis - elapsed) / (float) periodMillis;
    }

    /**
     * Formats an OTP code nicely with a space separator (e.g., "123 456" or "1234 5678").
     */
    public static String formatCode(String code) {
        if (code == null) {
            return "";
        }
        int len = code.length();
        if (len == 6) {
            return code.substring(0, 3) + " " + code.substring(3);
        }
        if (len == 8) {
            return code.substring(0, 4) + " " + code.substring(4);
        }
        if (len == 7) {
            return code.substring(0, 3) + " " + code.substring(3);
        }
        return code;
    }
}
