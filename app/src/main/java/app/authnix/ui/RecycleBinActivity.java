package app.authnix.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

import app.authnix.R;
import app.authnix.model.OtpAccount;
import app.authnix.storage.AccountRepository;

/**
 * 30-day soft-deleted accounts Recycle Bin (Restore, Delete Permanently, Empty Bin).
 */
public class RecycleBinActivity extends BaseSecureActivity {
    private AccountRepository repository;
    private final List<OtpAccount> items = new ArrayList<>();
    private BinAdapter adapter;
    private TextView tvEmpty;
    private MaterialButton btnEmptyBin;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recycle_bin);

        repository = AccountRepository.getInstance(this);
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        tvEmpty = findViewById(R.id.tvEmptyBin);
        btnEmptyBin = findViewById(R.id.btnEmptyBin);
        RecyclerView recycler = findViewById(R.id.recyclerBin);

        adapter = new BinAdapter();
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.setAdapter(adapter);

        btnEmptyBin.setOnClickListener(v -> {
            if (items.isEmpty()) return;
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Empty Recycle Bin?")
                    .setMessage("All deleted accounts will be permanently removed. This cannot be undone.")
                    .setPositiveButton("Empty", (d, w) -> {
                        repository.emptyRecycleBin();
                        refresh();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        items.clear();
        items.addAll(repository.getRecycleBinAccounts());
        adapter.notifyDataSetChanged();
        tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        btnEmptyBin.setEnabled(!items.isEmpty());
    }

    private final class BinAdapter extends RecyclerView.Adapter<BinAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_recycle_account, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            OtpAccount a = items.get(position);
            holder.tvIssuer.setText(a.getDisplayIssuer());
            holder.tvAccount.setText(a.getAccountName());

            long deletedAt = a.getDeletedAt() == null ? System.currentTimeMillis() : a.getDeletedAt();
            long remainingMs = Math.max(0L, AccountRepository.RECYCLE_BIN_RETENTION_MS - (System.currentTimeMillis() - deletedAt));
            long remainingDays = remainingMs / (24L * 60L * 60L * 1000L);
            holder.tvExpires.setText("Auto-deletes in " + remainingDays + " day(s)");

            holder.btnRestore.setOnClickListener(v -> {
                repository.restoreFromRecycleBin(a.getId());
                Toast.makeText(RecycleBinActivity.this, "Restored " + a.getDisplayIssuer(), Toast.LENGTH_SHORT).show();
                refresh();
            });

            holder.btnDeleteForever.setOnClickListener(v ->
                    new MaterialAlertDialogBuilder(RecycleBinActivity.this)
                            .setTitle("Delete permanently?")
                            .setMessage(a.getDisplayIssuer() + " cannot be recovered after deletion.")
                            .setPositiveButton("Delete", (d, w) -> {
                                repository.deletePermanently(a.getId());
                                refresh();
                            })
                            .setNegativeButton("Cancel", null)
                            .show()
            );
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        final class VH extends RecyclerView.ViewHolder {
            final TextView tvIssuer;
            final TextView tvAccount;
            final TextView tvExpires;
            final MaterialButton btnRestore;
            final MaterialButton btnDeleteForever;

            VH(@NonNull View itemView) {
                super(itemView);
                tvIssuer = itemView.findViewById(R.id.tvIssuer);
                tvAccount = itemView.findViewById(R.id.tvAccount);
                tvExpires = itemView.findViewById(R.id.tvExpires);
                btnRestore = itemView.findViewById(R.id.btnRestore);
                btnDeleteForever = itemView.findViewById(R.id.btnDeleteForever);
            }
        }
    }
}
