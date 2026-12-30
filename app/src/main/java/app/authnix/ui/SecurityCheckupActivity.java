package app.authnix.ui;

import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.Executors;

import app.authnix.R;
import app.authnix.model.OtpAccount;
import app.authnix.model.OtpAlgorithm;
import app.authnix.security.Base32Codec;
import app.authnix.security.NtpClockChecker;
import app.authnix.storage.AccountRepository;
import app.authnix.storage.SettingsStore;

/**
 * Audits vault health: backup age, weak/short secrets, SHA1 usage, app lock status,
 * FLAG_SECURE screenshot protection, and manual SNTP clock drift detection.
 */
public class SecurityCheckupActivity extends BaseSecureActivity {
    private static final int LEVEL_GOOD = 0;
    private static final int LEVEL_WARN = 1;
    private static final int LEVEL_INFO = 2;

    private static final class CheckItem {
        final String title;
        final String subtitle;
        final int level;

        CheckItem(String title, String subtitle, int level) {
            this.title = title;
            this.subtitle = subtitle;
            this.level = level;
        }
    }

    private final List<CheckItem> items = new ArrayList<>();
    private CheckupAdapter adapter;
    private TextView tvScore;
    private TextView tvScoreDetail;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_security_checkup);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        tvScore = findViewById(R.id.tvScore);
        tvScoreDetail = findViewById(R.id.tvScoreDetail);
        MaterialButton btnCheckClock = findViewById(R.id.btnCheckClock);
        RecyclerView recycler = findViewById(R.id.recyclerCheckup);

        adapter = new CheckupAdapter();
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.setAdapter(adapter);

        btnCheckClock.setOnClickListener(v -> runClockCheck());
    }

    @Override
    protected void onResume() {
        super.onResume();
        runAudit();
    }

    private void runAudit() {
        items.clear();
        AccountRepository repo = AccountRepository.getInstance(this);
        SettingsStore settings = SettingsStore.getInstance(this);
        List<OtpAccount> accounts = repo.getActiveAccounts();

        int warnings = 0;

        // 1. App lock check
        if (settings.isAppLockActive()) {
            String mode = settings.isBiometricEnabled() && settings.isPinEnabled()
                    ? "Biometric + Custom PIN enabled"
                    : (settings.isBiometricEnabled() ? "Biometric unlock enabled" : "Custom PIN lock enabled");
            items.add(new CheckItem("App Lock", mode, LEVEL_GOOD));
        } else {
            warnings++;
            items.add(new CheckItem("App Lock Disabled", "Enable Biometrics or a custom PIN in Settings.", LEVEL_WARN));
        }

        // 2. Screenshot protection
        if (settings.isScreenshotBlockEnabled()) {
            items.add(new CheckItem("Screen Protection (FLAG_SECURE)", "Screenshots and screen recording are blocked.", LEVEL_GOOD));
        } else {
            warnings++;
            items.add(new CheckItem("Screen Protection Off", "Enable FLAG_SECURE in Settings to block captures.", LEVEL_WARN));
        }

        // 3. Backup age check
        long lastBackup = settings.getLastBackupAt();
        if (lastBackup == 0L) {
            warnings++;
            items.add(new CheckItem("No Encrypted Backup Yet", "Create a password-encrypted backup in Settings.", LEVEL_WARN));
        } else {
            long ageDays = (System.currentTimeMillis() - lastBackup) / (24L * 60L * 60L * 1000L);
            String dateStr = DateFormat.getDateInstance().format(new Date(lastBackup));
            if (settings.isModifiedSinceBackup() || ageDays > 30) {
                warnings++;
                items.add(new CheckItem("Backup Needs Update", "Last backup: " + dateStr + " (" + ageDays + "d ago).", LEVEL_WARN));
            } else {
                items.add(new CheckItem("Backup Up to Date", "Last encrypted backup: " + dateStr, LEVEL_GOOD));
            }
        }

        // 4. Short/weak secrets check
        int shortSecrets = 0;
        int sha1Count = 0;
        for (OtpAccount a : accounts) {
            try {
                byte[] decoded = Base32Codec.decode(a.getSecretBase32());
                if (decoded.length < 10) shortSecrets++;
            } catch (Exception e) {
                shortSecrets++;
            }
            if (a.getAlgorithm() == OtpAlgorithm.SHA1) {
                sha1Count++;
            }
        }
        if (shortSecrets > 0) {
            warnings++;
            items.add(new CheckItem("Short or Weak Secrets", shortSecrets + " account(s) have keys shorter than 80 bits.", LEVEL_WARN));
        } else {
            items.add(new CheckItem("Secret Key Strength", "All " + accounts.size() + " account keys are 80+ bits.", LEVEL_GOOD));
        }

        // 5. SHA1 compatibility note
        if (sha1Count > 0) {
            items.add(new CheckItem("SHA1 Usage Note", sha1Count + " account(s) use SHA1 (standard for most services).", LEVEL_INFO));
        }

        // 6. NTP clock drift check
        long lastNtp = settings.getLastNtpCheckAt();
        if (lastNtp > 0L) {
            long driftSec = Math.abs(settings.getLastNtpDriftMillis()) / 1000L;
            if (driftSec >= 10) {
                warnings++;
                items.add(new CheckItem("Clock Drift Detected", "Device clock is off by ~" + driftSec + "s.", LEVEL_WARN));
            } else {
                items.add(new CheckItem("Clock Synced", "Last drift: " + driftSec + "s (within safe TOTP window).", LEVEL_GOOD));
            }
        } else {
            items.add(new CheckItem("Clock Sync Not Checked", "Tap 'Check Time Sync (SNTP)' above to verify.", LEVEL_INFO));
        }

        tvScore.setText(warnings == 0 ? "Vault Looks Great" : warnings + " Item(s) Need Attention");
        tvScoreDetail.setText("Audited " + accounts.size() + " active account(s) • Offline-first encryption active");
        adapter.notifyDataSetChanged();
    }

    private void runClockCheck() {
        Toast.makeText(this, "Checking NTP time sync…", Toast.LENGTH_SHORT).show();
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                NtpClockChecker.Result result = NtpClockChecker.checkDrift();
                SettingsStore.getInstance(this).recordNtpCheck(result.driftMillis);
                runOnUiThread(() -> {
                    Toast.makeText(this, "Clock drift: " + (result.driftMillis / 1000.0) + "s", Toast.LENGTH_LONG).show();
                    runAudit();
                });
            } catch (Exception e) {
                runOnUiThread(() ->
                        Toast.makeText(this, "Time sync check failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    private final class CheckupAdapter extends RecyclerView.Adapter<CheckupAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_checkup, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            CheckItem item = items.get(position);
            holder.tvTitle.setText(item.title);
            holder.tvSubtitle.setText(item.subtitle);

            int colorRes = item.level == LEVEL_GOOD
                    ? R.color.authnix_success
                    : (item.level == LEVEL_WARN ? R.color.authnix_warning_amber : R.color.authnix_teal);
            GradientDrawable dot = new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);
            dot.setColor(ContextCompat.getColor(holder.itemView.getContext(), colorRes));
            holder.statusDot.setBackground(dot);
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        final class VH extends RecyclerView.ViewHolder {
            final View statusDot;
            final TextView tvTitle;
            final TextView tvSubtitle;

            VH(@NonNull View itemView) {
                super(itemView);
                statusDot = itemView.findViewById(R.id.statusDot);
                tvTitle = itemView.findViewById(R.id.tvTitle);
                tvSubtitle = itemView.findViewById(R.id.tvSubtitle);
            }
        }
    }
}
