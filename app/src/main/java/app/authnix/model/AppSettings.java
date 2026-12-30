package app.authnix.model;

/**
 * Non-secret UI and lock configuration preferences.
 */
public class AppSettings {
    public static final int THEME_SYSTEM = 0;
    public static final int THEME_LIGHT = 1;
    public static final int THEME_DARK = 2;

    private int themeMode = THEME_DARK;
    private boolean screenshotBlockEnabled = true;
    private boolean autoHideCodes = false;
    private int clipboardClearSeconds = 30;
    private int lockTimeoutSeconds = 60;
    private boolean biometricEnabled = false;
    private boolean pinEnabled = false;
    private long lastBackupAt = 0L;
    private boolean modifiedSinceBackup = false;
    private long lastNtpDriftMillis = 0L;
    private long lastNtpCheckAt = 0L;

    public int getThemeMode() {
        return themeMode;
    }

    public void setThemeMode(int themeMode) {
        this.themeMode = themeMode;
    }

    public boolean isScreenshotBlockEnabled() {
        return screenshotBlockEnabled;
    }

    public void setScreenshotBlockEnabled(boolean screenshotBlockEnabled) {
        this.screenshotBlockEnabled = screenshotBlockEnabled;
    }

    public boolean isAutoHideCodes() {
        return autoHideCodes;
    }

    public void setAutoHideCodes(boolean autoHideCodes) {
        this.autoHideCodes = autoHideCodes;
    }

    public int getClipboardClearSeconds() {
        return clipboardClearSeconds;
    }

    public void setClipboardClearSeconds(int clipboardClearSeconds) {
        this.clipboardClearSeconds = clipboardClearSeconds;
    }

    public int getLockTimeoutSeconds() {
        return lockTimeoutSeconds;
    }

    public void setLockTimeoutSeconds(int lockTimeoutSeconds) {
        this.lockTimeoutSeconds = lockTimeoutSeconds;
    }

    public boolean isBiometricEnabled() {
        return biometricEnabled;
    }

    public void setBiometricEnabled(boolean biometricEnabled) {
        this.biometricEnabled = biometricEnabled;
    }

    public boolean isPinEnabled() {
        return pinEnabled;
    }

    public void setPinEnabled(boolean pinEnabled) {
        this.pinEnabled = pinEnabled;
    }

    public long getLastBackupAt() {
        return lastBackupAt;
    }

    public void setLastBackupAt(long lastBackupAt) {
        this.lastBackupAt = lastBackupAt;
    }

    public boolean isModifiedSinceBackup() {
        return modifiedSinceBackup;
    }

    public void setModifiedSinceBackup(boolean modifiedSinceBackup) {
        this.modifiedSinceBackup = modifiedSinceBackup;
    }

    public long getLastNtpDriftMillis() {
        return lastNtpDriftMillis;
    }

    public void setLastNtpDriftMillis(long lastNtpDriftMillis) {
        this.lastNtpDriftMillis = lastNtpDriftMillis;
    }

    public long getLastNtpCheckAt() {
        return lastNtpCheckAt;
    }

    public void setLastNtpCheckAt(long lastNtpCheckAt) {
        this.lastNtpCheckAt = lastNtpCheckAt;
    }

    public boolean isAppLockActive() {
        return biometricEnabled || pinEnabled;
    }
}
