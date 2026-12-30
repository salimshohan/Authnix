package app.authnix.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.List;

import app.authnix.R;
import app.authnix.model.AccountGroup;
import app.authnix.storage.AccountRepository;

/**
 * Create, rename, and delete account groups/categories.
 */
public class GroupManagerActivity extends BaseSecureActivity {
    private AccountRepository repository;
    private final List<AccountGroup> groups = new ArrayList<>();
    private GroupAdapter adapter;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_group_manager);

        repository = AccountRepository.getInstance(this);
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        RecyclerView recycler = findViewById(R.id.recyclerGroups);
        adapter = new GroupAdapter();
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.setAdapter(adapter);

        FloatingActionButton fab = findViewById(R.id.fabAddGroup);
        fab.setOnClickListener(v -> showGroupDialog(null));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        groups.clear();
        groups.addAll(repository.getGroups());
        adapter.notifyDataSetChanged();
    }

    private void showGroupDialog(@Nullable AccountGroup existing) {
        EditText input = new EditText(this);
        input.setHint("Group name");
        if (existing != null) {
            input.setText(existing.getName());
        }
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        FrameLayout container = new FrameLayout(this);
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(input);

        new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? "New Group" : "Rename Group")
                .setView(container)
                .setPositiveButton("Save", (d, w) -> {
                    String name = input.getText() == null ? "" : input.getText().toString().trim();
                    if (name.isEmpty()) return;
                    if (existing == null) {
                        repository.addGroup(name);
                    } else {
                        repository.renameGroup(existing.getId(), name);
                    }
                    refresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private final class GroupAdapter extends RecyclerView.Adapter<GroupAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_group, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            AccountGroup g = groups.get(position);
            holder.tvGroupName.setText(g.getName());
            holder.btnRename.setOnClickListener(v -> showGroupDialog(g));
            holder.btnDelete.setOnClickListener(v ->
                    new MaterialAlertDialogBuilder(GroupManagerActivity.this)
                            .setTitle("Delete group?")
                            .setMessage("Accounts in \"" + g.getName() + "\" will remain intact without a group.")
                            .setPositiveButton("Delete", (d, w) -> {
                                repository.deleteGroup(g.getId());
                                refresh();
                            })
                            .setNegativeButton("Cancel", null)
                            .show()
            );
        }

        @Override
        public int getItemCount() {
            return groups.size();
        }

        final class VH extends RecyclerView.ViewHolder {
            final TextView tvGroupName;
            final MaterialButton btnRename;
            final MaterialButton btnDelete;

            VH(@NonNull View itemView) {
                super(itemView);
                tvGroupName = itemView.findViewById(R.id.tvGroupName);
                btnRename = itemView.findViewById(R.id.btnRename);
                btnDelete = itemView.findViewById(R.id.btnDelete);
            }
        }
    }
}
