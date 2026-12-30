package app.authnix.storage;

import android.content.Context;
import android.content.SharedPreferences;

import app.authnix.model.AppSettings;

/**
 * Non-secret SharedPreferences store for UI preferences, lock timeouts, backup timestamps,
 * and salted PBKDF2 PIN hash record (never plaintext PINs or OTP secrets).
 */
public final class SettingsStore {
    private static final String PREFS_NAME = "authnix_settings";

    private static final String KEY_THEME_MODE = "theme_mode";
    private static final String KEY_SCREENSHOT_BLOCK = "screenshot_block";
    private static final String KEY_AUTO_HIDE = "auto_hide_codes";
    private static final String KEY_CLIPBOARD_SECONDS = "clipboard_clear_seconds";
    private static final String KEY_LOCK_TIMEOUT = "lock_timeout_seconds";
    private static final String KEY_BIOMETRIC_ENABLED = "biometric_enabled";
    private static final String KEY_PIN_ENABLED = "pin_enabled";
    private static final String KEY_PIN_HASH = "pin_hash_record";
    private static final String KEY_PIN_LENGTH = "pin_length";
    private static final String KEY_LAST_BACKUP_AT = "last_backup_at";
    private static final String KEY_MODIFIED_SINCE_BACKUP = "modified_since_backup";
    private static final String KEY_LAST_NTP_DRIFT = "last_ntp_drift_ms";
    private static final String KEY_LAST_NTP_CHECK = "last_ntp_check_at";

    private static SettingsStore instance;
    private final SharedPreferences prefs;

    private SettingsStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static synchronized SettingsStore getInstance(Context context) {
        if (instance == null) {
            instance = new SettingsStore(context);
        }
        return instance;
    }

    public AppSettings load() {
        AppSettings s = new AppSettings();
        s.setThemeMode(prefs.getInt(KEY_THEME_MODE, AppSettings.THEME_DARK));
        s.setScreenshotBlockEnabled(prefs.getBoolean(KEY_SCREENSHOT_BLOCK, true));
        s.setAutoHideCodes(prefs.getBoolean(KEY_AUTO_HIDE, false));
        s.setClipboardClearSeconds(prefs.getInt(KEY_CLIPBOARD_SECONDS, 30));
        s.setLockTimeoutSeconds(prefs.getInt(KEY_LOCK_TIMEOUT, 60));
        s.setBiometricEnabled(prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false));
        s.setPinEnabled(prefs.getBoolean(KEY_PIN_ENABLED, false));
        s.setLastBackupAt(prefs.getLong(KEY_LAST_BACKUP_AT, 0L));
        s.setModifiedSinceBackup(prefs.getBoolean(KEY_MODIFIED_SINCE_BACKUP, false));
        s.setLastNtpDriftMillis(prefs.getLong(KEY_LAST_NTP_DRIFT, 0L));
        s.setLastNtpCheckAt(prefs.getLong(KEY_LAST_NTP_CHECK, 0L));
        return s;
    }

    public int getThemeMode() {
        return prefs.getInt(KEY_THEME_MODE, AppSettings.THEME_DARK);
    }

    public void setThemeMode(int mode) {
        prefs.edit().putInt(KEY_THEME_MODE, mode).apply();
    }

    public boolean isScreenshotBlockEnabled() {
        return prefs.getBoolean(KEY_SCREENSHOT_BLOCK, true);
    }

    public void setScreenshotBlockEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SCREENSHOT_BLOCK, enabled).apply();
    }

    public boolean isAutoHideCodes() {
        return prefs.getBoolean(KEY_AUTO_HIDE, false);
    }

    public void setAutoHideCodes(boolean enabled) {
        prefs.edit().putBoolean(KEY_AUTO_HIDE, enabled).apply();
    }

    public int getClipboardClearSeconds() {
        return prefs.getInt(KEY_CLIPBOARD_SECONDS, 30);
    }

    public void setClipboardClearSeconds(int seconds) {
        prefs.edit().putInt(KEY_CLIPBOARD_SECONDS, seconds).apply();
    }

    public int getLockTimeoutSeconds() {
        return prefs.getInt(KEY_LOCK_TIMEOUT, 60);
    }

    public void setLockTimeoutSeconds(int seconds) {
        prefs.edit().putInt(KEY_LOCK_TIMEOUT, seconds).apply();
    }

    public boolean isBiometricEnabled() {
        return prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false);
    }

    public void setBiometricEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply();
    }

    public boolean isPinEnabled() {
        return prefs.getBoolean(KEY_PIN_ENABLED, false) && !getPinHash().isEmpty();
    }

    public String getPinHash() {
        return prefs.getString(KEY_PIN_HASH, "");
    }

    public int getPinLength() {
        return prefs.getInt(KEY_PIN_LENGTH, 6);
    }

    public void setPinRecord(String hashRecord, int length) {
        prefs.edit()
                .putBoolean(KEY_PIN_ENABLED, true)
                .putString(KEY_PIN_HASH, hashRecord)
                .putInt(KEY_PIN_LENGTH, length)
                .apply();
    }

    public void clearPin() {
        prefs.edit()
                .putBoolean(KEY_PIN_ENABLED, false)
                .remove(KEY_PIN_HASH)
                .apply();
    }

    public boolean isAppLockActive() {
        return isBiometricEnabled() || isPinEnabled();
    }

    public long getLastBackupAt() {
        return prefs.getLong(KEY_LAST_BACKUP_AT, 0L);
    }

    public void recordBackupCompleted() {
        prefs.edit()
                .putLong(KEY_LAST_BACKUP_AT, System.currentTimeMillis())
                .putBoolean(KEY_MODIFIED_SINCE_BACKUP, false)
                .apply();
    }

    public boolean isModifiedSinceBackup() {
        return prefs.getBoolean(KEY_MODIFIED_SINCE_BACKUP, false);
    }

    public void setModifiedSinceBackup(boolean modified) {
        prefs.edit().putBoolean(KEY_MODIFIED_SINCE_BACKUP, modified).apply();
    }

    public long getLastNtpDriftMillis() {
        return prefs.getLong(KEY_LAST_NTP_DRIFT, 0L);
    }

    public long getLastNtpCheckAt() {
        return prefs.getLong(KEY_LAST_NTP_CHECK, 0L);
    }

    public void recordNtpCheck(long driftMillis) {
        prefs.edit()
                .putLong(KEY_LAST_NTP_DRIFT, driftMillis)
                .putLong(KEY_LAST_NTP_CHECK, System.currentTimeMillis())
                .apply();
    }
}
