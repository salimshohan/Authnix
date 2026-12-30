package app.authnix.security;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import app.authnix.model.OtpAccount;
import app.authnix.model.OtpAlgorithm;
import app.authnix.model.OtpType;

/**
 * Pure Java parser and builder for standard otpauth://totp and otpauth://hotp URIs.
 */
public final class OtpUriParser {
    private OtpUriParser() {
    }

    /**
     * Parses an otpauth:// URI into an {@link OtpAccount}.
     *
     * @throws IllegalArgumentException if the URI is invalid or missing a valid Base32 secret.
     */
    public static OtpAccount parse(String rawUri) {
        if (rawUri == null || rawUri.trim().isEmpty()) {
            throw new IllegalArgumentException("URI is empty");
        }
        String trimmed = rawUri.trim();
        if (!trimmed.toLowerCase(Locale.ROOT).startsWith("otpauth://")) {
            throw new IllegalArgumentException("URI must start with otpauth://");
        }

        // Parse manually rather than relying on java.net.URI strictly for non-encoded spaces/chars
        String withoutScheme = trimmed.substring("otpauth://".length());
        int queryIdx = withoutScheme.indexOf('?');
        String pathPart = queryIdx >= 0 ? withoutScheme.substring(0, queryIdx) : withoutScheme;
        String queryPart = queryIdx >= 0 ? withoutScheme.substring(queryIdx + 1) : "";

        int slashIdx = pathPart.indexOf('/');
        if (slashIdx < 0) {
            throw new IllegalArgumentException("Invalid otpauth URI format");
        }

        String typeStr = pathPart.substring(0, slashIdx).toLowerCase(Locale.ROOT);
        if (!"totp".equals(typeStr) && !"hotp".equals(typeStr)) {
            throw new IllegalArgumentException("Unsupported OTP type: " + typeStr);
        }

        String rawLabel = urlDecode(pathPart.substring(slashIdx + 1));
        Map<String, String> params = parseQuery(queryPart);

        String secret = params.get("secret");
        if (secret == null || !Base32Codec.isValid(secret)) {
            throw new IllegalArgumentException("Missing or invalid Base32 secret");
        }

        String issuerFromLabel = "";
        String accountName = rawLabel;
        int colonIdx = rawLabel.indexOf(':');
        if (colonIdx >= 0) {
            issuerFromLabel = rawLabel.substring(0, colonIdx).trim();
            accountName = rawLabel.substring(colonIdx + 1).trim();
        } else {
            accountName = rawLabel.trim();
        }

        String issuerParam = params.get("issuer");
        String issuer = (issuerParam != null && !issuerParam.trim().isEmpty())
                ? issuerParam.trim()
                : issuerFromLabel;

        OtpAccount account = new OtpAccount();
        account.setType("hotp".equals(typeStr) ? OtpType.HOTP : OtpType.TOTP);
        account.setIssuer(issuer);
        account.setAccountName(accountName);
        account.setSecretBase32(Base32Codec.normalize(secret));
        account.setAlgorithm(OtpAlgorithm.fromString(params.get("algorithm")));

        String digitsStr = params.get("digits");
        if (digitsStr != null) {
            try {
                account.setDigits(Integer.parseInt(digitsStr.trim()));
            } catch (NumberFormatException ignored) {
                account.setDigits(6);
            }
        }

        if (account.getType() == OtpType.TOTP) {
            String periodStr = params.get("period");
            if (periodStr != null) {
                try {
                    account.setPeriodSeconds(Integer.parseInt(periodStr.trim()));
                } catch (NumberFormatException ignored) {
                    account.setPeriodSeconds(30);
                }
            }
        } else {
            String counterStr = params.get("counter");
            if (counterStr != null) {
                try {
                    account.setCounter(Long.parseLong(counterStr.trim()));
                } catch (NumberFormatException ignored) {
                    account.setCounter(0L);
                }
            }
        }

        account.setIconKey(account.getIssuer());
        return account;
    }

    /**
     * Builds a standard otpauth:// URI string from an {@link OtpAccount}.
     */
    public static String build(OtpAccount account) {
        if (account == null) {
            throw new IllegalArgumentException("Account must not be null");
        }
        String type = account.getType() == OtpType.HOTP ? "hotp" : "totp";
        String issuer = account.getIssuer();
        String name = account.getAccountName();

        String label;
        if (!issuer.isEmpty() && !name.isEmpty()) {
            label = urlEncode(issuer) + ":" + urlEncode(name);
        } else if (!issuer.isEmpty()) {
            label = urlEncode(issuer);
        } else {
            label = urlEncode(name.isEmpty() ? "Account" : name);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("otpauth://").append(type).append('/').append(label);
        sb.append("?secret=").append(Base32Codec.normalize(account.getSecretBase32()));

        if (!issuer.isEmpty()) {
            sb.append("&issuer=").append(urlEncode(issuer));
        }
        sb.append("&algorithm=").append(account.getAlgorithm().getLabel());
        sb.append("&digits=").append(account.getDigits());

        if (account.getType() == OtpType.TOTP) {
            sb.append("&period=").append(account.getPeriodSeconds());
        } else {
            sb.append("&counter=").append(account.getCounter());
        }

        return sb.toString();
    }

    private static Map<String, String> parseQuery(String query) {
        Map<String, String> map = new LinkedHashMap<>();
        if (query == null || query.isEmpty()) {
            return map;
        }
        String[] pairs = query.split("&");
        for (String pair : pairs) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            if (eq >= 0) {
                String k = urlDecode(pair.substring(0, eq)).toLowerCase(Locale.ROOT);
                String v = urlDecode(pair.substring(eq + 1));
                map.put(k, v);
            }
        }
        return map;
    }

    private static String urlDecode(String value) {
        // Replace literal '+' only when URL-encoded properly; URLDecoder handles %XX and '+'
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    /**
     * Extracts the query parameter {@code data} from a URI string safely.
     */
    public static String extractQueryParam(String rawUri, String paramName) {
        if (rawUri == null || paramName == null) {
            return null;
        }
        int q = rawUri.indexOf('?');
        if (q < 0) {
            return null;
        }
        String query = rawUri.substring(q + 1);
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq >= 0) {
                String k = pair.substring(0, eq).toLowerCase(Locale.ROOT);
                if (paramName.toLowerCase(Locale.ROOT).equals(k)) {
                    return URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
                }
            }
        }
        return null;
    }

    /**
     * Quick check if URI looks like a Google Authenticator migration export.
     */
    public static boolean isGoogleMigrationUri(String rawUri) {
        if (rawUri == null) {
            return false;
        }
        return rawUri.trim().toLowerCase(Locale.ROOT).startsWith("otpauth-migration://");
    }

    /**
     * Quick check if URI looks like a standard otpauth URI.
     */
    public static boolean isOtpAuthUri(String rawUri) {
        if (rawUri == null) {
            return false;
        }
        return rawUri.trim().toLowerCase(Locale.ROOT).startsWith("otpauth://");
    }

    @SuppressWarnings("unused")
    private static URI unusedRef() {
        return null;
    }
}
