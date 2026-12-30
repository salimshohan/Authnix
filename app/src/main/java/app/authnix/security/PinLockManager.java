package app.authnix.security;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Pure Java custom 4- or 6-digit PIN hashing and constant-time verification
 * using PBKDF2WithHmacSHA256 and a random 16-byte salt.
 */
public final class PinLockManager {
    private static final String KDF_ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 120_000;
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;

    private PinLockManager() {
    }

    public static boolean isValidPinFormat(String pin) {
        if (pin == null) return false;
        int len = pin.length();
        if (len != 4 && len != 6) return false;
        for (int i = 0; i < len; i++) {
            char c = pin.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    /**
     * Generates a salted PBKDF2 hash record formatted as {@code iterations:saltBase64:hashBase64}.
     */
    public static String hashPin(String pin) throws GeneralSecurityException {
        return hashPin(pin, ITERATIONS);
    }

    public static String hashPin(String pin, int iterations) throws GeneralSecurityException {
        if (!isValidPinFormat(pin)) {
            throw new IllegalArgumentException("PIN must be exactly 4 or 6 digits");
        }
        byte[] salt = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(salt);
        byte[] derived = derive(pin.toCharArray(), salt, iterations);
        return iterations + ":" + Base64.getEncoder().encodeToString(salt) + ":" + Base64.getEncoder().encodeToString(derived);
    }

    /**
     * Verifies a candidate PIN against a stored record using constant-time comparison.
     */
    public static boolean verifyPin(String candidatePin, String storedRecord) {
        if (candidatePin == null || storedRecord == null || storedRecord.isEmpty()) {
            return false;
        }
        String[] parts = storedRecord.split(":");
        if (parts.length != 3) {
            return false;
        }
        try {
            int iterations = Integer.parseInt(parts[0]);
            byte[] salt = Base64.getDecoder().decode(parts[1]);
            byte[] expected = Base64.getDecoder().decode(parts[2]);
            byte[] actual = derive(candidatePin.toCharArray(), salt, iterations);
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Extracts the configured PIN length (4 or 6) if available, otherwise defaults to 0.
     */
    private static byte[] derive(char[] pin, byte[] salt, int iterations) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(pin, salt, iterations, KEY_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(KDF_ALGORITHM);
            return factory.generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }
}
