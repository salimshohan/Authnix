package app.authnix.model;

/**
 * Supported HMAC hash algorithms for RFC 4226 / RFC 6238 OTP generation.
 */
public enum OtpAlgorithm {
    SHA1("SHA1", "HmacSHA1"),
    SHA256("SHA256", "HmacSHA256"),
    SHA512("SHA512", "HmacSHA512");

    private final String label;
    private final String jcaName;

    OtpAlgorithm(String label, String jcaName) {
        this.label = label;
        this.jcaName = jcaName;
    }

    public String getLabel() {
        return label;
    }

    public String getJcaName() {
        return jcaName;
    }

    public static OtpAlgorithm fromString(String value) {
        if (value == null) {
            return SHA1;
        }
        String normalized = value.trim().toUpperCase(java.util.Locale.ROOT).replace("-", "").replace("_", "");
        if ("SHA256".equals(normalized) || "HMACSHA256".equals(normalized)) {
            return SHA256;
        }
        if ("SHA512".equals(normalized) || "HMACSHA512".equals(normalized)) {
            return SHA512;
        }
        return SHA1;
    }
}
