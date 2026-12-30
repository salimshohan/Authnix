package app.authnix.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import app.authnix.R;
import app.authnix.model.OtpAccount;
import app.authnix.model.OtpType;
import app.authnix.security.HotpGenerator;
import app.authnix.security.TotpGenerator;
import app.authnix.util.IconCatalog;

/**
 * RecyclerView adapter displaying OTP accounts with live TOTP countdown rings,
 * HOTP increment button, auto-hide reveal toggle, warning highlight at <=5s, and overflow menu.
 */
public class OtpAdapter extends RecyclerView.Adapter<OtpAdapter.ViewHolder> {

    public interface Listener {
        void onCopyCode(OtpAccount account, String rawCode);
        void onEditAccount(OtpAccount account);
        void onTogglePin(OtpAccount account);
        void onExportQr(OtpAccount account);
        void onDeleteAccount(OtpAccount account);
        void onHotpIncrement(OtpAccount account);
    }

    private final List<OtpAccount> items = new ArrayList<>();
    private final Set<String> revealedIds = new HashSet<>();
    private final Listener listener;
    private boolean autoHide = false;

    public OtpAdapter(Listener listener) {
        this.listener = listener;
        setHasStableIds(true);
    }

    public void setItems(List<OtpAccount> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    public List<OtpAccount> getItems() {
        return new ArrayList<>(items);
    }

    public void setAutoHide(boolean autoHide) {
        if (this.autoHide != autoHide) {
            this.autoHide = autoHide;
            if (autoHide) {
                revealedIds.clear();
            }
            notifyDataSetChanged();
        }
    }

    public void moveItem(int fromPosition, int toPosition) {
        if (fromPosition < 0 || toPosition < 0 || fromPosition >= items.size() || toPosition >= items.size()) {
            return;
        }
        Collections.swap(items, fromPosition, toPosition);
        notifyItemMoved(fromPosition, toPosition);
    }

    @Override
    public long getItemId(int position) {
        return items.get(position).getId().hashCode();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_otp_account, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        OtpAccount account = items.get(position);
        Context ctx = holder.itemView.getContext();

        IconCatalog.Badge badge = IconCatalog.resolve(account.getIconKey(), account.getIssuer());
        holder.tvBadge.setText(badge.monogram);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(badge.color);
        holder.tvBadge.setBackground(bg);

        holder.tvIssuer.setText(account.getDisplayIssuer());
        if (account.getAccountName().isEmpty()) {
            holder.tvAccountName.setVisibility(View.GONE);
        } else {
            holder.tvAccountName.setVisibility(View.VISIBLE);
            holder.tvAccountName.setText(account.getAccountName());
        }
        holder.ivPinned.setVisibility(account.isPinned() ? View.VISIBLE : View.GONE);

        long nowMillis = System.currentTimeMillis();
        long nowSeconds = nowMillis / 1000L;
        String rawCode;
        try {
            if (account.getType() == OtpType.HOTP) {
                rawCode = HotpGenerator.generate(account.getSecretBase32(), account.getCounter(),
                        account.getDigits(), account.getAlgorithm());
                holder.countdownRing.setVisibility(View.GONE);
                holder.btnHotpNext.setVisibility(View.VISIBLE);
                holder.btnHotpNext.setOnClickListener(v -> listener.onHotpIncrement(account));
            } else {
                int period = account.getPeriodSeconds();
                rawCode = TotpGenerator.generate(account.getSecretBase32(), nowSeconds, period,
                        account.getDigits(), account.getAlgorithm());
                int rem = TotpGenerator.getRemainingSeconds(nowSeconds, period);
                float progress = TotpGenerator.getRemainingProgress(nowMillis, period);
                holder.countdownRing.setVisibility(View.VISIBLE);
                holder.countdownRing.setProgress(progress, rem);
                holder.btnHotpNext.setVisibility(View.GONE);

                if (rem <= 3) {
                    holder.tvCode.setTextColor(ContextCompat.getColor(ctx, R.color.authnix_warning_red));
                } else if (rem <= 5) {
                    holder.tvCode.setTextColor(ContextCompat.getColor(ctx, R.color.authnix_warning_amber));
                } else {
                    holder.tvCode.setTextColor(ContextCompat.getColor(ctx, R.color.authnix_code_text));
                }
            }
        } catch (Exception e) {
            rawCode = "ERROR";
        }

        if (account.getType() == OtpType.HOTP) {
            holder.tvCode.setTextColor(ContextCompat.getColor(ctx, R.color.authnix_code_text));
        }

        boolean isHidden = autoHide && !revealedIds.contains(account.getId());
        if (isHidden) {
            holder.tvCode.setText(maskCode(account.getDigits()));
            holder.btnReveal.setVisibility(View.VISIBLE);
            holder.btnReveal.setOnClickListener(v -> {
                if (revealedIds.contains(account.getId())) {
                    revealedIds.remove(account.getId());
                } else {
                    revealedIds.add(account.getId());
                }
                notifyItemChanged(holder.getBindingAdapterPosition());
            });
        } else {
            holder.tvCode.setText(TotpGenerator.formatCode(rawCode));
            holder.btnReveal.setVisibility(autoHide ? View.VISIBLE : View.GONE);
            holder.btnReveal.setOnClickListener(v -> {
                revealedIds.remove(account.getId());
                notifyItemChanged(holder.getBindingAdapterPosition());
            });
        }

        final String finalCode = rawCode;
        holder.itemView.setOnClickListener(v -> listener.onCopyCode(account, finalCode));
        holder.btnMore.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(ctx, v);
            popup.inflate(R.menu.menu_account_item);
            popup.getMenu().findItem(R.id.action_pin)
                    .setTitle(account.isPinned() ? "Unpin" : "Pin to Top");
            popup.setOnMenuItemClickListener(item -> {
                int id = item.getItemId();
                if (id == R.id.action_copy) {
                    listener.onCopyCode(account, finalCode);
                } else if (id == R.id.action_edit) {
                    listener.onEditAccount(account);
                } else if (id == R.id.action_pin) {
                    listener.onTogglePin(account);
                } else if (id == R.id.action_export_qr) {
                    listener.onExportQr(account);
                } else if (id == R.id.action_delete) {
                    listener.onDeleteAccount(account);
                }
                return true;
            });
            popup.show();
        });
    }

    private String maskCode(int digits) {
        if (digits == 8) return "•••• ••••";
        if (digits == 7) return "••• ••••";
        return "••• •••";
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvBadge;
        final TextView tvIssuer;
        final TextView tvAccountName;
        final TextView tvCode;
        final ImageView ivPinned;
        final CountdownRingView countdownRing;
        final ImageButton btnHotpNext;
        final ImageButton btnReveal;
        final ImageButton btnMore;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvBadge = itemView.findViewById(R.id.tvBadge);
            tvIssuer = itemView.findViewById(R.id.tvIssuer);
            tvAccountName = itemView.findViewById(R.id.tvAccountName);
            tvCode = itemView.findViewById(R.id.tvCode);
            ivPinned = itemView.findViewById(R.id.ivPinned);
            countdownRing = itemView.findViewById(R.id.countdownRing);
            btnHotpNext = itemView.findViewById(R.id.btnHotpNext);
            btnReveal = itemView.findViewById(R.id.btnReveal);
            btnMore = itemView.findViewById(R.id.btnMore);
        }
    }
}
