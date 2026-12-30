package app.authnix.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.WindowManager;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import app.authnix.AuthnixApp;
import app.authnix.storage.SettingsStore;

/**
 * Base Activity applying FLAG_SECURE (when enabled or forced), theme, and auto-lock gating.
 */
public abstract class BaseSecureActivity extends AppCompatActivity {

    protected boolean requiresUnlock() {
        return true;
    }

    protected boolean forceScreenshotBlock() {
        return false;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyScreenSecurity();
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyScreenSecurity();
        if (requiresUnlock() && AuthnixApp.getInstance().isLocked()) {
            Intent intent = new Intent(this, LockActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
        }
    }

    protected void applyScreenSecurity() {
        boolean block = forceScreenshotBlock() || SettingsStore.getInstance(this).isScreenshotBlockEnabled();
        if (block) {
            getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
    }
}
