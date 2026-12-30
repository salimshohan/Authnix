package app.authnix;

import android.app.Application;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ProcessLifecycleOwner;

import app.authnix.model.AppSettings;
import app.authnix.storage.SettingsStore;

/**
 * Authnix Application entry point. Manages Material theme mode and ProcessLifecycleOwner auto-lock.
 */
public class AuthnixApp extends Application implements DefaultLifecycleObserver {
    private static AuthnixApp instance;

    private boolean isLocked = true;
    private boolean initializedLock = false;
    private long backgroundedAtElapsed = 0L;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        SettingsStore settings = SettingsStore.getInstance(this);
        applyTheme(settings.getThemeMode());
        isLocked = settings.isAppLockActive();
        initializedLock = true;
        ProcessLifecycleOwner.get().getLifecycle().addObserver(this);
    }

    public static AuthnixApp getInstance() {
        return instance;
    }

    public static void applyTheme(int themeMode) {
        switch (themeMode) {
            case AppSettings.THEME_LIGHT:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                break;
            case AppSettings.THEME_DARK:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                break;
            default:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                break;
        }
    }

    public boolean isLocked() {
        SettingsStore settings = SettingsStore.getInstance(this);
        if (!settings.isAppLockActive()) {
            isLocked = false;
            return false;
        }
        return isLocked;
    }

    public void unlock() {
        isLocked = false;
        backgroundedAtElapsed = 0L;
    }

    public void lockNow() {
        if (SettingsStore.getInstance(this).isAppLockActive()) {
            isLocked = true;
        }
    }

    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
        if (!initializedLock) return;
        SettingsStore settings = SettingsStore.getInstance(this);
        if (!settings.isAppLockActive()) {
            isLocked = false;
            return;
        }
        if (backgroundedAtElapsed > 0L) {
            long elapsedSec = (SystemClock.elapsedRealtime() - backgroundedAtElapsed) / 1000L;
            if (elapsedSec >= settings.getLockTimeoutSeconds()) {
                isLocked = true;
            }
            backgroundedAtElapsed = 0L;
        }
    }

    @Override
    public void onStop(@NonNull LifecycleOwner owner) {
        if (SettingsStore.getInstance(this).isAppLockActive()) {
            backgroundedAtElapsed = SystemClock.elapsedRealtime();
            if (SettingsStore.getInstance(this).getLockTimeoutSeconds() == 0) {
                isLocked = true;
            }
        }
    }
}
