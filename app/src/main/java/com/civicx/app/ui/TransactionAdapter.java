package com.civicx.app.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.model.WalletTransaction;

import java.util.List;

/**
 * Custom RecyclerView Adapter for WalletTransaction items.
 *
 * Assignment 3 requirements demonstrated here:
 *   ✅ Custom Adapter  — extends RecyclerView.Adapter with a typed ViewHolder
 *   ✅ Data Source     — data comes from SQLite via CivicXRepository.getUserTransactions()
 *   ✅ Context Menu    — each item is long-clickable; the Fragment registers it
 *   ✅ Click handling  — single tap opens voucher pass; long tap triggers context menu
 */
public class TransactionAdapter extends RecyclerView.Adapter<TransactionAdapter.TxViewHolder> {

    // ── Listener interfaces ──────────────────────────────────────────────────
    public interface OnItemClickListener {
        void onItemClick(WalletTransaction tx, int position);
    }

    public interface OnItemLongClickListener {
        boolean onItemLongClick(WalletTransaction tx, int position, View anchor);
    }

    // ── Fields ───────────────────────────────────────────────────────────────
    private final List<WalletTransaction> items;
    private OnItemClickListener     clickListener;
    private OnItemLongClickListener longClickListener;

    // ── Constructor ──────────────────────────────────────────────────────────
    public TransactionAdapter(List<WalletTransaction> items) {
        this.items = items;
    }

    public void setOnItemClickListener(OnItemClickListener l)         { this.clickListener     = l; }
    public void setOnItemLongClickListener(OnItemLongClickListener l) { this.longClickListener = l; }

    // ── Adapter overrides ────────────────────────────────────────────────────
    @NonNull
    @Override
    public TxViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_transaction_rv, parent, false);
        return new TxViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull TxViewHolder h, int position) {
        WalletTransaction tx = items.get(position);
        Context ctx = h.itemView.getContext();

        h.tvTitle.setText(tx.title);
        h.tvMeta.setText(tx.sourceDetail + "  •  "
                + CivicXRepository.formatRelativeTime(tx.createdAt));

        boolean isCredit = "CREDIT".equals(tx.txType);
        h.tvAmount.setText((isCredit ? "+" : "−") + tx.amount);
        h.tvAmount.setTextColor(ContextCompat.getColor(ctx,
                isCredit ? R.color.civicx_success : R.color.civicx_secondary));

        // Icon tint reflects credit vs debit
        h.ivIcon.setImageResource(isCredit ? R.drawable.ic_coin : R.drawable.ic_redeem);
        h.ivIcon.setColorFilter(ContextCompat.getColor(ctx, R.color.civicx_on_primary));
        View iconBg = (View) h.ivIcon.getParent();
        iconBg.setBackgroundResource(
                isCredit ? R.drawable.bg_icon_primary : R.drawable.bg_badge_secondary);

        // Single-tap
        h.itemView.setOnClickListener(v -> {
            if (clickListener != null) clickListener.onItemClick(tx, h.getAdapterPosition());
        });

        // Long-tap — delegate to Fragment for context menu or popup
        h.itemView.setOnLongClickListener(v -> {
            if (longClickListener != null)
                return longClickListener.onItemLongClick(tx, h.getAdapterPosition(), v);
            return false;
        });
    }

    @Override
    public int getItemCount() { return items.size(); }

    // ── ViewHolder ───────────────────────────────────────────────────────────
    static class TxViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivIcon;
        final TextView  tvTitle;
        final TextView  tvMeta;
        final TextView  tvAmount;

        TxViewHolder(@NonNull View itemView) {
            super(itemView);
            ivIcon   = itemView.findViewById(R.id.iv_tx_icon);
            tvTitle  = itemView.findViewById(R.id.tv_tx_title);
            tvMeta   = itemView.findViewById(R.id.tv_tx_meta);
            tvAmount = itemView.findViewById(R.id.tv_tx_amount);
        }
    }
}
