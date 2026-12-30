package app.authnix.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;

import app.authnix.R;
import app.authnix.model.OtpAccount;
import app.authnix.security.BackupManager;
import app.authnix.security.GoogleMigrationParser;
import app.authnix.storage.AccountRepository;
import app.authnix.storage.VaultData;

/**
 * Displays parsed accounts from Google Authenticator migration QR, encrypted Authnix backup,
 * or unencrypted Aegis JSON so users can pick which accounts to import and skip duplicates.
 */
public class MigrationPreviewActivity extends BaseSecureActivity {
    public static final String EXTRA_MIGRATION_URI = "extra_migration_uri";
    public static final String EXTRA_ENCRYPTED_BACKUP_JSON = "extra_encrypted_backup_json";
    public static final String EXTRA_AEGIS_JSON = "extra_aegis_json";

    private static final class Entry {
        final OtpAccount account;
        final boolean isDuplicate;
        boolean selected;

        Entry(OtpAccount account, boolean isDuplicate) {
            this.account = account;
            this.isDuplicate = isDuplicate;
            this.selected = !isDuplicate;
        }
    }

    private AccountRepository repository;
    private final List<Entry> entries = new ArrayList<>();
    private PreviewAdapter adapter;
    private TextView tvSummary;
    private CheckBox cbSkipDuplicates;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_migration_preview);

        repository = AccountRepository.getInstance(this);
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        tvSummary = findViewById(R.id.tvSummary);
        cbSkipDuplicates = findViewById(R.id.cbSkipDuplicates);
        RecyclerView recycler = findViewById(R.id.recyclerPreview);
        MaterialButton btnImport = findViewById(R.id.btnImportSelected);

        adapter = new PreviewAdapter();
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.setAdapter(adapter);

        btnImport.setOnClickListener(v -> performImport());

        String migrationUri = getIntent().getStringExtra(EXTRA_MIGRATION_URI);
        String encryptedJson = getIntent().getStringExtra(EXTRA_ENCRYPTED_BACKUP_JSON);
        String aegisJson = getIntent().getStringExtra(EXTRA_AEGIS_JSON);

        if (migrationUri != null) {
            try {
                loadAccounts(GoogleMigrationParser.parseUri(migrationUri), "Google Authenticator Migration");
            } catch (Exception e) {
                failAndClose("Invalid migration QR: " + e.getMessage());
            }
        } else if (encryptedJson != null) {
            promptBackupPassword(encryptedJson);
        } else if (aegisJson != null) {
            try {
                loadAccounts(BackupManager.importAegisJson(aegisJson), "Aegis JSON Export");
            } catch (Exception e) {
                failAndClose("Invalid Aegis JSON: " + e.getMessage());
            }
        } else {
            failAndClose("No import data provided.");
        }
    }

    private void promptBackupPassword(String encryptedJson) {
        TextInputEditText input = new TextInputEditText(this);
        input.setHint("Backup password");
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        android.widget.FrameLayout container = new android.widget.FrameLayout(this);
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(input);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Decrypt Backup")
                .setMessage("Enter the password used when this Authnix backup was created.")
                .setView(container)
                .setCancelable(false)
                .setPositiveButton("Decrypt", (d, w) -> {
                    String pwd = input.getText() == null ? "" : input.getText().toString();
                    try {
                        VaultData data = BackupManager.importEncrypted(encryptedJson, pwd.toCharArray());
                        loadAccounts(data.getAccounts(), "Authnix Encrypted Backup");
                    } catch (Exception e) {
                        failAndClose("Decryption failed. Check your password.");
                    }
                })
                .setNegativeButton("Cancel", (d, w) -> finish())
                .show();
    }

    private void loadAccounts(List<OtpAccount> accounts, String sourceLabel) {
        entries.clear();
        int dupCount = 0;
        for (OtpAccount a : accounts) {
            boolean dup = repository.hasDuplicate(a);
            if (dup) dupCount++;
            entries.add(new Entry(a, dup));
        }
        tvSummary.setText("Source: " + sourceLabel + " • " + accounts.size() + " found (" + dupCount + " duplicates)");
        adapter.notifyDataSetChanged();
    }

    private void performImport() {
        List<OtpAccount> toImport = new ArrayList<>();
        boolean skipDup = cbSkipDuplicates.isChecked();
        for (Entry e : entries) {
            if (e.selected) {
                if (skipDup && e.isDuplicate) continue;
                toImport.add(e.account);
            }
        }
        if (toImport.isEmpty()) {
            Toast.makeText(this, "No new accounts selected.", Toast.LENGTH_SHORT).show();
            return;
        }
        repository.addImportedAccounts(toImport, skipDup);
        Toast.makeText(this, "Imported " + toImport.size() + " account(s).", Toast.LENGTH_SHORT).show();
        finish();
    }

    private void failAndClose(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        finish();
    }

    private final class PreviewAdapter extends RecyclerView.Adapter<PreviewAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_migration_account, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Entry e = entries.get(position);
            holder.tvIssuer.setText(e.account.getDisplayIssuer());
            holder.tvAccount.setText(e.account.getAccountName());
            if (e.isDuplicate) {
                holder.tvStatus.setVisibility(View.VISIBLE);
                holder.tvStatus.setText("Already exists in vault");
            } else {
                holder.tvStatus.setVisibility(View.GONE);
            }
            holder.cbSelect.setOnCheckedChangeListener(null);
            holder.cbSelect.setChecked(e.selected);
            holder.cbSelect.setOnCheckedChangeListener((buttonView, isChecked) -> e.selected = isChecked);
            holder.itemView.setOnClickListener(v -> holder.cbSelect.setChecked(!holder.cbSelect.isChecked()));
        }

        @Override
        public int getItemCount() {
            return entries.size();
        }

        final class VH extends RecyclerView.ViewHolder {
            final CheckBox cbSelect;
            final TextView tvIssuer;
            final TextView tvAccount;
            final TextView tvStatus;

            VH(@NonNull View itemView) {
                super(itemView);
                cbSelect = itemView.findViewById(R.id.cbSelect);
                tvIssuer = itemView.findViewById(R.id.tvIssuer);
                tvAccount = itemView.findViewById(R.id.tvAccount);
                tvStatus = itemView.findViewById(R.id.tvStatus);
            }
        }
    }
}
