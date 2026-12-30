package app.authnix.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import app.authnix.AuthnixApp;
import app.authnix.R;
import app.authnix.security.BiometricHelper;
import app.authnix.security.PinLockManager;
import app.authnix.storage.SettingsStore;

/**
 * Biometric or custom 4/6-digit PIN unlock screen.
 */
public class LockActivity extends BaseSecureActivity {
    private SettingsStore settings;
    private TextInputEditText etPin;
    private TextView tvPinError;
    private boolean biometricTriggered = false;

    @Override
    protected boolean requiresUnlock() {
        return false;
    }

    @Override
    protected boolean forceScreenshotBlock() {
        return true;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lock);

        settings = SettingsStore.getInstance(this);
        LinearLayout pinContainer = findViewById(R.id.pinContainer);
        etPin = findViewById(R.id.etPin);
        tvPinError = findViewById(R.id.tvPinError);
        MaterialButton btnUnlockPin = findViewById(R.id.btnUnlockPin);
        MaterialButton btnUnlockBiometric = findViewById(R.id.btnUnlockBiometric);

        if (!settings.isAppLockActive()) {
            AuthnixApp.getInstance().unlock();
            finish();
            return;
        }

        if (settings.isPinEnabled()) {
            pinContainer.setVisibility(View.VISIBLE);
            btnUnlockPin.setOnClickListener(v -> verifyPin());
        }

        if (settings.isBiometricEnabled() && BiometricHelper.canAuthenticate(this)) {
            btnUnlockBiometric.setVisibility(View.VISIBLE);
            btnUnlockBiometric.setOnClickListener(v -> launchBiometric());
        }

        // Prevent bypassing lock with Back button
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                moveTaskToBack(true);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!biometricTriggered && settings.isBiometricEnabled() && BiometricHelper.canAuthenticate(this)) {
            biometricTriggered = true;
            launchBiometric();
        }
    }

    private void launchBiometric() {
        BiometricHelper.authenticate(
                this,
                getString(R.string.lock_title),
                getString(R.string.lock_subtitle),
                new BiometricHelper.Callback() {
                    @Override
                    public void onSuccess() {
                        AuthnixApp.getInstance().unlock();
                        finish();
                    }

                    @Override
                    public void onError(String message) {
                        // Allow user to retry or use PIN
                    }
                }
        );
    }

    private void verifyPin() {
        String candidate = etPin.getText() == null ? "" : etPin.getText().toString().trim();
        if (PinLockManager.verifyPin(candidate, settings.getPinHash())) {
            tvPinError.setVisibility(View.GONE);
            AuthnixApp.getInstance().unlock();
            finish();
        } else {
            tvPinError.setText(R.string.lock_invalid_pin);
            tvPinError.setVisibility(View.VISIBLE);
            etPin.setText("");
        }
    }
}
