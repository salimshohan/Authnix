package app.authnix.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.splashscreen.SplashScreen;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import app.authnix.AuthnixApp;
import app.authnix.R;
import app.authnix.model.AccountGroup;
import app.authnix.model.OtpAccount;
import app.authnix.security.BackupManager;
import app.authnix.security.OtpUriParser;
import app.authnix.storage.AccountRepository;
import app.authnix.storage.SettingsStore;
import app.authnix.util.ClipboardHelper;

/**
 * Main home screen showing OTP accounts with search, group filters, pinned section,
 * drag-and-drop reordering, backup reminder banner, and quick-add FAB.
 */
public class MainActivity extends BaseSecureActivity implements OtpAdapter.Listener {
    private static final String FILTER_ALL = "__ALL__";
    private static final String FILTER_PINNED = "__PINNED__";

    private AccountRepository repository;
    private SettingsStore settings;
    private OtpAdapter adapter;
    private RecyclerView recyclerAccounts;
    private LinearLayout emptyState;
    private LinearLayout backupBanner;
    private ChipGroup chipGroupFilters;
    private EditText etSearch;

    private String currentFilter = FILTER_ALL;
    private String searchQuery = "";
    private final Handler tickerHandler = new Handler(Looper.getMainLooper());
    private final Runnable tickerRunnable = new Runnable() {
        @Override
        public void run() {
            adapter.notifyDataSetChanged();
            tickerHandler.postDelayed(this, 500L);
        }
    };

    private ActivityResultLauncher<String[]> importFileLauncher;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        repository = AccountRepository.getInstance(this);
        settings = SettingsStore.getInstance(this);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        backupBanner = findViewById(R.id.backupBanner);
        MaterialButton btnBannerBackup = findViewById(R.id.btnBannerBackup);
        etSearch = findViewById(R.id.etSearch);
        chipGroupFilters = findViewById(R.id.chipGroupFilters);
        recyclerAccounts = findViewById(R.id.recyclerAccounts);
        emptyState = findViewById(R.id.emptyState);
        FloatingActionButton fabAdd = findViewById(R.id.fabAdd);

        adapter = new OtpAdapter(this);
        recyclerAccounts.setLayoutManager(new LinearLayoutManager(this));
        recyclerAccounts.setAdapter(adapter);
        attachDragAndDrop();

        importFileLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri != null) {
                        handleImportFileUri(uri);
                    }
                }
        );

        toolbar.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.menu_security_checkup) {
                startActivity(new Intent(this, SecurityCheckupActivity.class));
                return true;
            } else if (id == R.id.menu_groups) {
                startActivity(new Intent(this, GroupManagerActivity.class));
                return true;
            } else if (id == R.id.menu_recycle_bin) {
                startActivity(new Intent(this, RecycleBinActivity.class));
                return true;
            } else if (id == R.id.menu_settings) {
                startActivity(new Intent(this, SettingsActivity.class));
                return true;
            } else if (id == R.id.menu_lock_now) {
                if (settings.isAppLockActive()) {
                    AuthnixApp.getInstance().lockNow();
                    startActivity(new Intent(this, LockActivity.class));
                } else {
                    Toast.makeText(this, "Enable Biometric or PIN lock in Settings first.", Toast.LENGTH_SHORT).show();
                }
                return true;
            }
            return false;
        });

        btnBannerBackup.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s == null ? "" : s.toString().trim().toLowerCase(Locale.ROOT);
                refreshList();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        fabAdd.setOnClickListener(v -> showAddOptions());

        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIncomingIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        adapter.setAutoHide(settings.isAutoHideCodes());
        buildFilterChips();
        refreshList();
        updateBackupBanner();
        tickerHandler.removeCallbacks(tickerRunnable);
        tickerHandler.post(tickerRunnable);
    }

    @Override
    protected void onPause() {
        super.onPause();
        tickerHandler.removeCallbacks(tickerRunnable);
    }

    private void showAddOptions() {
        String[] options = new String[]{
                getString(R.string.action_scan_qr),
                getString(R.string.action_enter_manually),
                getString(R.string.action_import_file)
        };
        new MaterialAlertDialogBuilder(this)
                .setTitle("Add Account")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        startActivity(new Intent(this, ScanQrActivity.class));
                    } else if (which == 1) {
                        startActivity(new Intent(this, AccountFormActivity.class));
                    } else {
                        importFileLauncher.launch(new String[]{"application/json", "text/*", "*/*"});
                    }
                })
                .show();
    }

    private void handleIncomingIntent(@Nullable Intent intent) {
        if (intent == null || intent.getData() == null) return;
        String raw = intent.getData().toString();
        intent.setData(null);
        if (OtpUriParser.isGoogleMigrationUri(raw)) {
            Intent preview = new Intent(this, MigrationPreviewActivity.class);
            preview.putExtra(MigrationPreviewActivity.EXTRA_MIGRATION_URI, raw);
            startActivity(preview);
        } else if (OtpUriParser.isOtpAuthUri(raw)) {
            try {
                OtpAccount parsed = OtpUriParser.parse(raw);
                repository.upsertAccount(parsed);
                Toast.makeText(this, "Added " + parsed.getDisplayIssuer(), Toast.LENGTH_SHORT).show();
                refreshList();
            } catch (Exception e) {
                Toast.makeText(this, "Invalid otpauth URI: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }

    private void handleImportFileUri(Uri uri) {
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

    private void buildFilterChips() {
        chipGroupFilters.removeAllViews();
        addChip(getString(R.string.chip_all), FILTER_ALL);
        addChip(getString(R.string.chip_pinned), FILTER_PINNED);
        for (AccountGroup g : repository.getGroups()) {
            addChip(g.getName(), g.getName());
        }
    }

    private void addChip(String label, String key) {
        Chip chip = new Chip(this);
        chip.setText(label);
        chip.setCheckable(true);
        chip.setChecked(key.equals(currentFilter));
        chip.setOnClickListener(v -> {
            currentFilter = key;
            refreshList();
        });
        chipGroupFilters.addView(chip);
    }

    private void refreshList() {
        List<OtpAccount> all = repository.getActiveAccounts();
        List<OtpAccount> filtered = new ArrayList<>();
        for (OtpAccount a : all) {
            if (FILTER_PINNED.equals(currentFilter) && !a.isPinned()) continue;
            if (!FILTER_ALL.equals(currentFilter) && !FILTER_PINNED.equals(currentFilter)) {
                if (!currentFilter.equalsIgnoreCase(a.getGroup())) continue;
            }
            if (!searchQuery.isEmpty()) {
                String hay = (a.getIssuer() + " " + a.getAccountName() + " " + a.getGroup()).toLowerCase(Locale.ROOT);
                if (!hay.contains(searchQuery)) continue;
            }
            filtered.add(a);
        }
        adapter.setItems(filtered);
        emptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        recyclerAccounts.setVisibility(filtered.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void updateBackupBanner() {
        boolean hasAccounts = !repository.getActiveAccounts().isEmpty();
        boolean needsBackup = hasAccounts && (settings.isModifiedSinceBackup() || settings.getLastBackupAt() == 0L);
        backupBanner.setVisibility(needsBackup ? View.VISIBLE : View.GONE);
    }

    private void attachDragAndDrop() {
        ItemTouchHelper.SimpleCallback callback = new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh, @NonNull RecyclerView.ViewHolder target) {
                if (!FILTER_ALL.equals(currentFilter) || !searchQuery.isEmpty()) {
                    return false;
                }
                adapter.moveItem(vh.getBindingAdapterPosition(), target.getBindingAdapterPosition());
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {
            }

            @Override
            public void clearView(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
                super.clearView(rv, vh);
                if (FILTER_ALL.equals(currentFilter) && searchQuery.isEmpty()) {
                    repository.saveOrder(adapter.getItems());
                }
            }
        };
        new ItemTouchHelper(callback).attachToRecyclerView(recyclerAccounts);
    }

    @Override
    public void onCopyCode(OtpAccount account, String rawCode) {
        ClipboardHelper.copyOtpCode(this, account.getDisplayIssuer(), rawCode, settings.getClipboardClearSeconds());
        Toast.makeText(this, getString(R.string.copied_to_clipboard, account.getDisplayIssuer()), Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onEditAccount(OtpAccount account) {
        Intent intent = new Intent(this, AccountFormActivity.class);
        intent.putExtra(AccountFormActivity.EXTRA_ACCOUNT_ID, account.getId());
        startActivity(intent);
    }

    @Override
    public void onTogglePin(OtpAccount account) {
        repository.togglePin(account.getId());
        refreshList();
    }

    @Override
    public void onExportQr(OtpAccount account) {
        Intent intent = new Intent(this, AccountQrExportActivity.class);
        intent.putExtra(AccountQrExportActivity.EXTRA_ACCOUNT_ID, account.getId());
        startActivity(intent);
    }

    @Override
    public void onDeleteAccount(OtpAccount account) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Move to Recycle Bin?")
                .setMessage(account.getDisplayIssuer() + " will be kept in the Recycle Bin for 30 days.")
                .setPositiveButton("Move", (d, w) -> {
                    repository.moveToRecycleBin(account.getId());
                    refreshList();
                    updateBackupBanner();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    public void onHotpIncrement(OtpAccount account) {
        repository.incrementHotpCounter(account.getId());
        refreshList();
    }
}
