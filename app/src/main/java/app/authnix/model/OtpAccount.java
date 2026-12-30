package app.authnix.model;

import java.util.Objects;
import java.util.UUID;

/**
 * Represents a single 2FA OTP account stored inside the Authnix vault.
 */
public class OtpAccount {
    private String id;
    private String issuer;
    private String accountName;
    private String secretBase32;
    private OtpType type;
    private OtpAlgorithm algorithm;
    private int digits;
    private int periodSeconds;
    private long counter;
    private String group;
    private String iconKey;
    private boolean pinned;
    private int sortOrder;
    private long createdAt;
    private long updatedAt;
    private Long deletedAt;

    public OtpAccount() {
        this.id = UUID.randomUUID().toString();
        this.issuer = "";
        this.accountName = "";
        this.secretBase32 = "";
        this.type = OtpType.TOTP;
        this.algorithm = OtpAlgorithm.SHA1;
        this.digits = 6;
        this.periodSeconds = 30;
        this.counter = 0L;
        this.group = "";
        this.iconKey = "";
        this.pinned = false;
        this.sortOrder = 0;
        long now = System.currentTimeMillis();
        this.createdAt = now;
        this.updatedAt = now;
        this.deletedAt = null;
    }

    public OtpAccount copy() {
        OtpAccount c = new OtpAccount();
        c.id = this.id;
        c.issuer = this.issuer;
        c.accountName = this.accountName;
        c.secretBase32 = this.secretBase32;
        c.type = this.type;
        c.algorithm = this.algorithm;
        c.digits = this.digits;
        c.periodSeconds = this.periodSeconds;
        c.counter = this.counter;
        c.group = this.group;
        c.iconKey = this.iconKey;
        c.pinned = this.pinned;
        c.sortOrder = this.sortOrder;
        c.createdAt = this.createdAt;
        c.updatedAt = this.updatedAt;
        c.deletedAt = this.deletedAt;
        return c;
    }

    public String getDisplayIssuer() {
        if (issuer != null && !issuer.trim().isEmpty()) {
            return issuer.trim();
        }
        if (accountName != null && !accountName.trim().isEmpty()) {
            return accountName.trim();
        }
        return "Account";
    }

    public String getDuplicateKey() {
        String iss = issuer == null ? "" : issuer.trim().toLowerCase(java.util.Locale.ROOT);
        String acc = accountName == null ? "" : accountName.trim().toLowerCase(java.util.Locale.ROOT);
        String sec = secretBase32 == null ? "" : secretBase32.replaceAll("\\s+", "").replace("=", "").toUpperCase(java.util.Locale.ROOT);
        return iss + "|" + acc + "|" + sec;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = (id == null || id.trim().isEmpty()) ? UUID.randomUUID().toString() : id;
    }

    public String getIssuer() {
        return issuer == null ? "" : issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer == null ? "" : issuer.trim();
    }

    public String getAccountName() {
        return accountName == null ? "" : accountName;
    }

    public void setAccountName(String accountName) {
        this.accountName = accountName == null ? "" : accountName.trim();
    }

    public String getSecretBase32() {
        return secretBase32 == null ? "" : secretBase32;
    }

    public void setSecretBase32(String secretBase32) {
        this.secretBase32 = secretBase32 == null ? "" : secretBase32.replaceAll("[\\s-]+", "").toUpperCase(java.util.Locale.ROOT);
    }

    public OtpType getType() {
        return type == null ? OtpType.TOTP : type;
    }

    public void setType(OtpType type) {
        this.type = type == null ? OtpType.TOTP : type;
    }

    public OtpAlgorithm getAlgorithm() {
        return algorithm == null ? OtpAlgorithm.SHA1 : algorithm;
    }

    public void setAlgorithm(OtpAlgorithm algorithm) {
        this.algorithm = algorithm == null ? OtpAlgorithm.SHA1 : algorithm;
    }

    public int getDigits() {
        return digits;
    }

    public void setDigits(int digits) {
        if (digits < 6 || digits > 8) {
            this.digits = 6;
        } else {
            this.digits = digits;
        }
    }

    public int getPeriodSeconds() {
        return periodSeconds <= 0 ? 30 : periodSeconds;
    }

    public void setPeriodSeconds(int periodSeconds) {
        this.periodSeconds = periodSeconds <= 0 ? 30 : periodSeconds;
    }

    public long getCounter() {
        return Math.max(0L, counter);
    }

    public void setCounter(long counter) {
        this.counter = Math.max(0L, counter);
    }

    public String getGroup() {
        return group == null ? "" : group;
    }

    public void setGroup(String group) {
        this.group = group == null ? "" : group.trim();
    }

    public String getIconKey() {
        return iconKey == null ? "" : iconKey;
    }

    public void setIconKey(String iconKey) {
        this.iconKey = iconKey == null ? "" : iconKey.trim().toLowerCase(java.util.Locale.ROOT);
    }

    public boolean isPinned() {
        return pinned;
    }

    public void setPinned(boolean pinned) {
        this.pinned = pinned;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Long getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(Long deletedAt) {
        this.deletedAt = deletedAt;
    }

    public boolean isDeleted() {
        return deletedAt != null && deletedAt > 0L;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof OtpAccount)) return false;
        OtpAccount that = (OtpAccount) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
