package app.authnix.model;

/**
 * Supported One-Time Password generation modes.
 */
public enum OtpType {
    TOTP,
    HOTP;

    public static OtpType fromString(String value) {
        if (value == null) {
            return TOTP;
        }
        String normalized = value.trim().toUpperCase(java.util.Locale.ROOT);
        if ("HOTP".equals(normalized)) {
            return HOTP;
        }
        return TOTP;
    }
}
