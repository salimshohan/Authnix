package app.authnix.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.Date;
import java.util.concurrent.Executors;

import app.authnix.AuthnixApp;
import app.authnix.BuildConfig;
import app.authnix.R;
import app.authnix.model.AppSettings;
import app.authnix.security.BackupManager;
import app.authnix.security.BiometricHelper;
import app.authnix.security.NtpClockChecker;
import app.authnix.security.PinLockManager;
import app.authnix.storage.AccountRepository;
import app.authnix.storage.SettingsStore;

/**
 * Full Settings screen: Security, Lock Timeout, Custom PIN, Screenshot Protection,
 * Auto-Hide, Clipboard Clear, Theme, Backup/Restore, Import, NTP Check, Recycle Bin, About/Licenses.
 */
public class SettingsActivity extends BaseSecureActivity {
    private SettingsStore settings;
    private AccountRepository repository;
    private LinearLayout container;
    private String pendingExportPassword;

    private ActivityResultLauncher<String> exportBackupLauncher;
    private ActivityResultLauncher<String[]> importBackupLauncher;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        settings = SettingsStore.getInstance(this);
        repository = AccountRepository.getInstance(this);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        container = findViewById(R.id.settingsContainer);

        exportBackupLauncher = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/json"),
                this::writeEncryptedBackup
        );

        importBackupLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                this::readImportFile
        );
    }

    @Override
    protected void onResume() {
        super.onResume();
        rebuildUi();
    }

    private void rebuildUi() {
        container.removeAllViews();

        addSectionHeader("Security & Privacy");
        addSwitchRow("Biometric Unlock", "Use fingerprint or face to unlock Authnix",
                settings.isBiometricEnabled(), (btn, checked) -> {
                    if (checked && !BiometricHelper.canAuthenticate(this)) {
                        Toast.makeText(this, "No biometric or device credential enrolled.", Toast.LENGTH_SHORT).show();
                        btn.setChecked(false);
                        return;
                    }
                    settings.setBiometricEnabled(checked);
                    rebuildUi();
                });

        addActionRow("Custom PIN Lock",
                settings.isPinEnabled() ? "Enabled (" + settings.getPinLength() + " digits) • Tap to change or remove" : "Set a 4- or 6-digit app lock PIN",
                this::showPinDialog);

        addActionRow("Auto-Lock Timeout",
                formatTimeout(settings.getLockTimeoutSeconds()),
                this::showLockTimeoutDialog);

        addSwitchRow("Screenshot Protection (FLAG_SECURE)",
                "Block screenshots and recent-apps preview",
                settings.isScreenshotBlockEnabled(), (btn, checked) -> {
                    settings.setScreenshotBlockEnabled(checked);
                    applyScreenSecurity();
                });

        addSwitchRow("Auto-Hide OTP Codes",
                "Mask codes until tapped to reveal",
                settings.isAutoHideCodes(), (btn, checked) -> settings.setAutoHideCodes(checked));

        addActionRow("Clipboard Auto-Clear",
                settings.getClipboardClearSeconds() == 0 ? "Never" : settings.getClipboardClearSeconds() + " seconds",
                this::showClipboardTimeoutDialog);

        addSectionHeader("Appearance");
        addActionRow("Theme", formatTheme(settings.getThemeMode()), this::showThemeDialog);

        addSectionHeader("Backup & Import");
        String backupSub = settings.getLastBackupAt() == 0L
                ? "Never backed up"
                : "Last backup: " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(new Date(settings.getLastBackupAt()));
        addActionRow("Export Encrypted Backup", backupSub, this::promptExportPassword);
        addActionRow("Restore / Import JSON", "Authnix encrypted backup or Aegis JSON",
                () -> importBackupLauncher.launch(new String[]{"application/json", "text/*", "*/*"}));

        addSectionHeader("Tools");
        addActionRow("Check Time Sync (SNTP)",
                settings.getLastNtpCheckAt() == 0L
                        ? "Manual UDP check (no background network calls)"
                        : "Last drift: " + (settings.getLastNtpDriftMillis() / 1000.0) + "s",
                this::runNtpCheck);
        addActionRow("Manage Groups", "Create, rename, or delete categories",
                () -> startActivity(new Intent(this, GroupManagerActivity.class)));
        addActionRow("Recycle Bin", "Restore or permanently delete items (30-day retention)",
                () -> startActivity(new Intent(this, RecycleBinActivity.class)));
        addActionRow("Security Checkup", "Audit keys, backup age, and lock settings",
                () -> startActivity(new Intent(this, SecurityCheckupActivity.class)));

        addSectionHeader("About");
        addActionRow("Authnix v" + BuildConfig.VERSION_NAME,
                "Pure Java • Offline-first • Apache License 2.0",
                this::showAboutDialog);
    }

    private void addSectionHeader(String title) {
        TextView tv = new TextView(this);
        tv.setText(title.toUpperCase());
        tv.setTextSize(12f);
        tv.setTextColor(ContextCompat.getColor(this, R.color.authnix_teal));
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        int top = dp(18);
        tv.setPadding(dp(4), top, dp(4), dp(6));
        container.addView(tv);
    }

    private void addActionRow(String title, String subtitle, Runnable onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(12), dp(14), dp(12), dp(14));
        row.setBackgroundColor(ContextCompat.getColor(this, R.color.authnix_surface));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6);
        row.setLayoutParams(lp);
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> onClick.run());

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(15f);
        tvTitle.setTextColor(ContextCompat.getColor(this, R.color.authnix_text_primary));
        tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView tvSub = new TextView(this);
        tvSub.setText(subtitle);
        tvSub.setTextSize(13f);
        tvSub.setTextColor(ContextCompat.getColor(this, R.color.authnix_text_secondary));
        tvSub.setPadding(0, dp(2), 0, 0);

        row.addView(tvTitle);
        row.addView(tvSub);
        container.addView(row);
    }

    private void addSwitchRow(String title, String subtitle, boolean checked,
                              android.widget.CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        row.setBackgroundColor(ContextCompat.getColor(this, R.color.authnix_surface));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6);
        row.setLayoutParams(lp);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(15f);
        tvTitle.setTextColor(ContextCompat.getColor(this, R.color.authnix_text_primary));
        tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView tvSub = new TextView(this);
        tvSub.setText(subtitle);
        tvSub.setTextSize(13f);
        tvSub.setTextColor(ContextCompat.getColor(this, R.color.authnix_text_secondary));

        texts.addView(tvTitle);
        texts.addView(tvSub);

        MaterialSwitch sw = new MaterialSwitch(this);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener(listener);

        row.addView(texts);
        row.addView(sw);
        row.setOnClickListener(v -> sw.toggle());
        container.addView(row);
    }

    private void showPinDialog() {
        TextInputEditText input = new TextInputEditText(this);
        input.setHint("4 or 6 digit PIN");
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        FrameLayout frame = new FrameLayout(this);
        frame.setPadding(dp(20), dp(10), dp(20), 0);
        frame.addView(input);

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this)
                .setTitle("Custom PIN Lock")
                .setMessage("Enter a 4- or 6-digit PIN. It is stored using PBKDF2WithHmacSHA256 with a random salt.")
                .setView(frame)
                .setPositiveButton("Save PIN", (d, w) -> {
                    String pin = input.getText() == null ? "" : input.getText().toString().trim();
                    if (!PinLockManager.isValidPinFormat(pin)) {
                        Toast.makeText(this, "PIN must be exactly 4 or 6 digits.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        String hash = PinLockManager.hashPin(pin);
                        settings.setPinRecord(hash, pin.length());
                        Toast.makeText(this, "Custom PIN saved.", Toast.LENGTH_SHORT).show();
                        rebuildUi();
                    } catch (Exception e) {
                        Toast.makeText(this, "Failed to save PIN: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Cancel", null);

        if (settings.isPinEnabled()) {
            builder.setNeutralButton("Remove PIN", (d, w) -> {
                settings.clearPin();
                Toast.makeText(this, "PIN removed.", Toast.LENGTH_SHORT).show();
                rebuildUi();
            });
        }
        builder.show();
    }

    private void showLockTimeoutDialog() {
        String[] labels = new String[]{"Immediately", "30 seconds", "1 minute", "5 minutes", "15 minutes"};
        int[] values = new int[]{0, 30, 60, 300, 900};
        new MaterialAlertDialogBuilder(this)
                .setTitle("Auto-Lock Timeout")
                .setItems(labels, (d, which) -> {
                    settings.setLockTimeoutSeconds(values[which]);
                    rebuildUi();
                })
                .show();
    }

    private void showClipboardTimeoutDialog() {
        String[] labels = new String[]{"15 seconds", "30 seconds", "60 seconds", "Never"};
        int[] values = new int[]{15, 30, 60, 0};
        new MaterialAlertDialogBuilder(this)
                .setTitle("Clipboard Auto-Clear")
                .setItems(labels, (d, which) -> {
                    settings.setClipboardClearSeconds(values[which]);
                    rebuildUi();
                })
                .show();
    }

    private void showThemeDialog() {
        String[] labels = new String[]{"Follow System", "Light", "Dark"};
        int[] values = new int[]{AppSettings.THEME_SYSTEM, AppSettings.THEME_LIGHT, AppSettings.THEME_DARK};
        new MaterialAlertDialogBuilder(this)
                .setTitle("Choose Theme")
                .setItems(labels, (d, which) -> {
                    settings.setThemeMode(values[which]);
                    AuthnixApp.applyTheme(values[which]);
                    rebuildUi();
                })
                .show();
    }

    private void promptExportPassword() {
        TextInputEditText input = new TextInputEditText(this);
        input.setHint("Strong backup password");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        FrameLayout frame = new FrameLayout(this);
        frame.setPadding(dp(20), dp(10), dp(20), 0);
        frame.addView(input);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Encrypt Backup")
                .setMessage("Choose a password to encrypt your vault with PBKDF2WithHmacSHA256 + AES-256-GCM.")
                .setView(frame)
                .setPositiveButton("Continue", (d, w) -> {
                    String pwd = input.getText() == null ? "" : input.getText().toString();
                    if (pwd.length() < 6) {
                        Toast.makeText(this, "Password must be at least 6 characters.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    pendingExportPassword = pwd;
                    exportBackupLauncher.launch("authnix-backup.json");
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void writeEncryptedBackup(@Nullable Uri uri) {
        if (uri == null || pendingExportPassword == null) return;
        final String pwd = pendingExportPassword;
        pendingExportPassword = null;
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                String json = BackupManager.exportEncrypted(repository.createBackupSnapshot(), pwd.toCharArray());
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    os.write(json.getBytes(StandardCharsets.UTF_8));
                    os.flush();
                }
                settings.recordBackupCompleted();
                runOnUiThread(() -> {
                    Toast.makeText(this, "Encrypted backup saved.", Toast.LENGTH_SHORT).show();
                    rebuildUi();
                });
            } catch (Exception e) {
                runOnUiThread(() ->
                        Toast.makeText(this, "Backup failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void readImportFile(@Nullable Uri uri) {
        if (uri == null) return;
        try (InputStream is = getContentResolver().openInputStream(uri);
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
            String content = sb.toString();
            Intent preview = new Intent(this, MigrationPreviewActivity.class);
            if (BackupManager.isAuthnixEncryptedBackup(content)) {
                preview.putExtra(MigrationPreviewActivity.EXTRA_ENCRYPTED_BACKUP_JSON, content);
            } else {
                preview.putExtra(MigrationPreviewActivity.EXTRA_AEGIS_JSON, content);
            }
            startActivity(preview);
        } catch (Exception e) {
            Toast.makeText(this, "Could not read file: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void runNtpCheck() {
        Toast.makeText(this, "Checking NTP time sync…", Toast.LENGTH_SHORT).show();
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                NtpClockChecker.Result res = NtpClockChecker.checkDrift();
                settings.recordNtpCheck(res.driftMillis);
                runOnUiThread(() -> {
                    Toast.makeText(this, "Clock drift: " + (res.driftMillis / 1000.0) + "s (" + res.server + ")", Toast.LENGTH_LONG).show();
                    rebuildUi();
                });
            } catch (Exception e) {
                runOnUiThread(() ->
                        Toast.makeText(this, "SNTP check failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void showAboutDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("About Authnix")
                .setMessage("Version " + BuildConfig.VERSION_NAME + "\n\n"
                        + "Open-source, offline-first native Android 2FA authenticator built in pure Java.\n\n"
                        + "Crypto: RFC 6238 (TOTP), RFC 4226 (HOTP), AndroidKeyStore AES-256-GCM, PBKDF2WithHmacSHA256.\n\n"
                        + "Zero ads, zero trackers, zero cloud sync.\n\n"
                        + "License: Apache License 2.0\n"
                        + "Copyright 2026 Authnix Contributors.")
                .setPositiveButton("Close", null)
                .show();
    }

    private String formatTimeout(int sec) {
        if (sec == 0) return "Immediately";
        if (sec < 60) return sec + " seconds";
        return (sec / 60) + " minute(s)";
    }

    private String formatTheme(int mode) {
        if (mode == AppSettings.THEME_LIGHT) return "Light";
        if (mode == AppSettings.THEME_DARK) return "Dark";
        return "Follow System";
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    @SuppressWarnings("unused")
    private View unusedRef() {
        return null;
    }
}
