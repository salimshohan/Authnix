package app.authnix.util;

import android.graphics.Color;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Resolves clean local monogram badges and deterministic brand colors for common services.
 */
public final class IconCatalog {
    public static final class Badge {
        public final String monogram;
        public final int color;

        public Badge(String monogram, int color) {
            this.monogram = monogram;
            this.color = color;
        }
    }

    private static final Map<String, Integer> BRAND_COLORS = new HashMap<>();
    private static final int[] FALLBACK_COLORS = new int[]{
            Color.parseColor("#0D9488"), // Teal
            Color.parseColor("#2563EB"), // Blue
            Color.parseColor("#7C3AED"), // Violet
            Color.parseColor("#DB2777"), // Pink
            Color.parseColor("#D97706"), // Amber
            Color.parseColor("#059669"), // Emerald
            Color.parseColor("#DC2626"), // Red
            Color.parseColor("#4F46E5")  // Indigo
    };

    static {
        BRAND_COLORS.put("google", Color.parseColor("#2563EB"));
        BRAND_COLORS.put("gmail", Color.parseColor("#DC2626"));
        BRAND_COLORS.put("github", Color.parseColor("#334155"));
        BRAND_COLORS.put("gitlab", Color.parseColor("#EA580C"));
        BRAND_COLORS.put("microsoft", Color.parseColor("#0284C7"));
        BRAND_COLORS.put("apple", Color.parseColor("#475569"));
        BRAND_COLORS.put("amazon", Color.parseColor("#D97706"));
        BRAND_COLORS.put("aws", Color.parseColor("#D97706"));
        BRAND_COLORS.put("cloudflare", Color.parseColor("#EA580C"));
        BRAND_COLORS.put("discord", Color.parseColor("#4F46E5"));
        BRAND_COLORS.put("slack", Color.parseColor("#7C3AED"));
        BRAND_COLORS.put("dropbox", Color.parseColor("#2563EB"));
        BRAND_COLORS.put("facebook", Color.parseColor("#1D4ED8"));
        BRAND_COLORS.put("meta", Color.parseColor("#1D4ED8"));
        BRAND_COLORS.put("instagram", Color.parseColor("#DB2777"));
        BRAND_COLORS.put("x", Color.parseColor("#334155"));
        BRAND_COLORS.put("twitter", Color.parseColor("#0284C7"));
        BRAND_COLORS.put("reddit", Color.parseColor("#EA580C"));
        BRAND_COLORS.put("paypal", Color.parseColor("#1D4ED8"));
        BRAND_COLORS.put("stripe", Color.parseColor("#4F46E5"));
        BRAND_COLORS.put("binance", Color.parseColor("#CA8A04"));
        BRAND_COLORS.put("coinbase", Color.parseColor("#2563EB"));
        BRAND_COLORS.put("bitwarden", Color.parseColor("#1D4ED8"));
        BRAND_COLORS.put("proton", Color.parseColor("#6D28D9"));
        BRAND_COLORS.put("steam", Color.parseColor("#1E3A8A"));
        BRAND_COLORS.put("twitch", Color.parseColor("#7C3AED"));
        BRAND_COLORS.put("linkedin", Color.parseColor("#0369A1"));
        BRAND_COLORS.put("npm", Color.parseColor("#B91C1C"));
        BRAND_COLORS.put("digitalocean", Color.parseColor("#0284C7"));
    }

    private IconCatalog() {
    }

    public static Badge resolve(String iconKey, String issuer) {
        String label = (issuer != null && !issuer.trim().isEmpty()) ? issuer.trim() : "";
        String lookup = (iconKey != null && !iconKey.trim().isEmpty())
                ? iconKey.trim().toLowerCase(Locale.ROOT)
                : label.toLowerCase(Locale.ROOT);

        String monogram = buildMonogram(label.isEmpty() ? lookup : label);
        Integer matchedColor = null;
        for (Map.Entry<String, Integer> entry : BRAND_COLORS.entrySet()) {
            if (lookup.contains(entry.getKey())) {
                matchedColor = entry.getValue();
                break;
            }
        }
        if (matchedColor == null) {
            int hash = Math.abs(lookup.hashCode());
            matchedColor = FALLBACK_COLORS[hash % FALLBACK_COLORS.length];
        }
        return new Badge(monogram, matchedColor);
    }

    public static List<String> getPresets() {
        return Arrays.asList(
                "", "google", "github", "gitlab", "microsoft", "apple", "amazon",
                "aws", "cloudflare", "discord", "slack", "dropbox", "facebook",
                "instagram", "reddit", "paypal", "stripe", "coinbase", "bitwarden", "proton"
        );
    }

    private static String buildMonogram(String text) {
        if (text == null || text.trim().isEmpty()) {
            return "A";
        }
        String cleaned = text.trim();
        String[] parts = cleaned.split("[\\s._-]+");
        if (parts.length >= 2 && !parts[0].isEmpty() && !parts[1].isEmpty()) {
            return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase(Locale.ROOT);
        }
        return cleaned.length() >= 2
                ? cleaned.substring(0, 2).toUpperCase(Locale.ROOT)
                : cleaned.substring(0, 1).toUpperCase(Locale.ROOT);
    }
}
