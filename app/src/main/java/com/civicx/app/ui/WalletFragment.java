package com.civicx.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.ContextMenu;
import android.view.LayoutInflater;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.model.CommunityCause;
import com.civicx.app.model.RedemptionVoucher;
import com.civicx.app.model.RewardItem;
import com.civicx.app.model.User;
import com.civicx.app.model.WalletTransaction;
import com.google.android.material.button.MaterialButton;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * CivicWallet screen — Marketplace, Transactions, Community Pool.
 *
 * Assignment 3 requirements demonstrated here:
 *   ✅ Custom Adapter  — TransactionAdapter (RecyclerView.Adapter) in Transactions tab
 *   ✅ RecyclerView    — rv_transactions bound via TransactionAdapter
 *   ✅ Context Menu    — long-press on a transaction row (via registerForContextMenu)
 *   ✅ Popup Menu      — ⋮ button on every reward card (PopupMenu)
 *   ✅ Data Source     — all data from SQLite via CivicXRepository
 */
public class WalletFragment extends Fragment {

    // ── Fields ───────────────────────────────────────────────────────────────
    private CivicXRepository repo;

    private TextView tvWalletPill, tvWalletBalance, tvWalletCivicId;
    private TextView tabMarketplace, tabHistory, tabDonate;
    private LinearLayout panelMarketplace, panelDonate;
    private RecyclerView rvTransactions;

    private TransactionAdapter txAdapter;
    private final List<WalletTransaction> txList = new ArrayList<>();

    /** Transaction selected by the most recent long-press (for context menu). */
    private WalletTransaction contextTx;

    private String currentTab = "MARKETPLACE";

    // ── Fragment lifecycle ───────────────────────────────────────────────────

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_wallet_rewards, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        repo = new CivicXRepository(requireContext());

        // Header views
        tvWalletPill    = view.findViewById(R.id.tv_wallet_pill);
        tvWalletBalance = view.findViewById(R.id.tv_wallet_balance);
        tvWalletCivicId = view.findViewById(R.id.tv_wallet_civic_id);

        // Tab labels
        tabMarketplace = view.findViewById(R.id.wtab_marketplace);
        tabHistory     = view.findViewById(R.id.wtab_history);
        tabDonate      = view.findViewById(R.id.wtab_donate);

        // Panel containers
        panelMarketplace = view.findViewById(R.id.wpanel_marketplace);
        panelDonate      = view.findViewById(R.id.wpanel_donate);

        // ── RecyclerView + TransactionAdapter setup ──────────────────────────
        rvTransactions = view.findViewById(R.id.rv_transactions);
        txAdapter = new TransactionAdapter(txList);
        rvTransactions.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvTransactions.setAdapter(txAdapter);
        rvTransactions.setHasFixedSize(false);

        // Single-tap: open voucher pass if the tx originated from a redemption
        txAdapter.setOnItemClickListener((tx, pos) -> {
            if (tx.txType != null && tx.txType.startsWith("DEBIT") && tx.id > 0) {
                Intent i = new Intent(requireContext(), RewardVoucherPassActivity.class);
                i.putExtra("voucher_id", tx.id);
                startActivity(i);
            }
        });

        // Long-tap: register the row view for the system context menu
        txAdapter.setOnItemLongClickListener((tx, pos, anchor) -> {
            contextTx = tx;
            registerForContextMenu(anchor);
            anchor.showContextMenu();
            return true;
        });

        // Quick-action buttons on the hero card
        view.findViewById(R.id.btn_quick_redeem).setOnClickListener(v -> switchTab("MARKETPLACE"));
        view.findViewById(R.id.btn_quick_donate).setOnClickListener(v -> switchTab("DONATE"));

        // Tab clicks
        tabMarketplace.setOnClickListener(v -> switchTab("MARKETPLACE"));
        tabHistory.setOnClickListener(v -> switchTab("HISTORY"));
        tabDonate.setOnClickListener(v -> switchTab("DONATE"));
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshAll();
    }

    // ── Context Menu (long-press on transaction rows) ────────────────────────

    /**
     * Assignment 3 — Context Menu.
     * Inflated from menu_leaderboard_context.xml (reused for transactions).
     * Shows on long-press of any RecyclerView row.
     */
    @Override
    public void onCreateContextMenu(@NonNull ContextMenu menu, @NonNull View v,
                                    @Nullable ContextMenu.ContextMenuInfo menuInfo) {
        super.onCreateContextMenu(menu, v, menuInfo);
        MenuInflater inflater = requireActivity().getMenuInflater();
        inflater.inflate(R.menu.menu_transaction_context, menu);
        menu.setHeaderTitle(contextTx != null ? contextTx.title : "Transaction");
    }

    @Override
    public boolean onContextItemSelected(@NonNull MenuItem item) {
        if (contextTx == null) return super.onContextItemSelected(item);
        int id = item.getItemId();

        if (id == R.id.ctx_tx_share) {
            Toast.makeText(requireContext(),
                    "Sharing: " + contextTx.title, Toast.LENGTH_SHORT).show();
            return true;

        } else if (id == R.id.ctx_tx_copy) {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    requireContext().getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            android.content.ClipData clip = android.content.ClipData.newPlainText(
                    "Transaction", contextTx.title + " • " + contextTx.amount);
            if (cm != null) cm.setPrimaryClip(clip);
            Toast.makeText(requireContext(), "Copied to clipboard", Toast.LENGTH_SHORT).show();
            return true;

        } else if (id == R.id.ctx_tx_report) {
            Toast.makeText(requireContext(),
                    "Transaction flagged for review", Toast.LENGTH_SHORT).show();
            return true;
        }

        return super.onContextItemSelected(item);
    }

    // ── Tab switching ────────────────────────────────────────────────────────

    private void switchTab(String tab) {
        currentTab = tab;
        styleTab(tabMarketplace, "MARKETPLACE".equals(tab));
        styleTab(tabHistory,     "HISTORY".equals(tab));
        styleTab(tabDonate,      "DONATE".equals(tab));

        panelMarketplace.setVisibility("MARKETPLACE".equals(tab) ? View.VISIBLE : View.GONE);
        // The RecyclerView lives inside wpanel_history in the XML
        View panelHistory = requireView().findViewById(R.id.wpanel_history);
        panelHistory.setVisibility("HISTORY".equals(tab) ? View.VISIBLE : View.GONE);
        panelDonate.setVisibility("DONATE".equals(tab) ? View.VISIBLE : View.GONE);
    }

    private void styleTab(TextView tv, boolean active) {
        tv.setTextColor(ContextCompat.getColor(requireContext(),
                active ? R.color.civicx_primary : R.color.civicx_on_surface_variant));
    }

    // ── Data loading ─────────────────────────────────────────────────────────

    private void refreshAll() {
        User user = repo.getCurrentUser();
        if (user == null) return;

        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        String bal = nf.format(user.walletBalance);
        tvWalletPill.setText(bal);
        tvWalletBalance.setText(bal);
        tvWalletCivicId.setText(user.civicId);

        refreshMarketplace(user, nf);
        refreshTransactions(user);
        refreshDonate(user, nf);

        switchTab(currentTab);
    }

    // ── Marketplace panel ────────────────────────────────────────────────────

    private void refreshMarketplace(User user, NumberFormat nf) {
        panelMarketplace.removeAllViews();
        List<RewardItem> rewards = repo.getActiveRewards();

        for (RewardItem r : rewards) {
            View card = LayoutInflater.from(requireContext())
                    .inflate(R.layout.item_reward_card, panelMarketplace, false);

            TextView tvTitle   = card.findViewById(R.id.tv_reward_title);
            TextView tvPartner = card.findViewById(R.id.tv_reward_partner);
            TextView tvCost    = card.findViewById(R.id.tv_reward_cost);
            TextView tvDesc    = card.findViewById(R.id.tv_reward_desc);
            TextView tvElig    = card.findViewById(R.id.tv_reward_eligibility);
            MaterialButton btnRedeem = card.findViewById(R.id.btn_redeem_reward);

            // ── Popup Menu — ⋮ button on the reward card ──────────────────
            // Assignment 3 requirement: Popup Menu on individual list items
            View btnMore = card.findViewById(R.id.btn_reward_more);
            if (btnMore != null) {
                btnMore.setOnClickListener(anchor -> showRewardPopupMenu(anchor, r));
            }

            tvTitle.setText(r.title);
            tvPartner.setText(r.partnerName + " • " + r.inventoryRemaining + " left");
            tvCost.setText(nf.format(r.coinCost));
            tvDesc.setText(r.description);

            boolean canAfford = user.walletBalance >= r.coinCost && r.inventoryRemaining > 0;
            tvElig.setText(r.inventoryRemaining <= 0 ? "Out of stock"
                    : canAfford ? "Sufficient balance"
                    : "Need " + (r.coinCost - user.walletBalance) + " more coins");
            tvElig.setTextColor(ContextCompat.getColor(requireContext(),
                    canAfford ? R.color.civicx_success : R.color.civicx_error));

            btnRedeem.setText("Redeem " + r.coinCost + " Coins");
            btnRedeem.setEnabled(canAfford);
            btnRedeem.setOnClickListener(v -> {
                RedemptionVoucher voucher = repo.redeemReward(user.id, r.id);
                if (voucher == null) {
                    Toast.makeText(requireContext(),
                            "Unable to redeem — insufficient balance, out of stock, or limit reached.",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                refreshAll();
                Intent i = new Intent(requireContext(), RewardVoucherPassActivity.class);
                i.putExtra("voucher_id", voucher.id);
                startActivity(i);
            });

            panelMarketplace.addView(card);
        }
    }

    /**
     * Popup Menu — shown when the user taps ⋮ on a reward card.
     * Assignment 3 requirement: Popup Menu for per-item actions.
     */
    private void showRewardPopupMenu(View anchor, RewardItem reward) {
        PopupMenu popup = new PopupMenu(requireContext(), anchor);
        popup.inflate(R.menu.menu_reward_popup);
        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.popup_share_reward) {
                Toast.makeText(requireContext(),
                        "Sharing \"" + reward.title + "\"", Toast.LENGTH_SHORT).show();
                return true;
            } else if (id == R.id.popup_add_wishlist) {
                Toast.makeText(requireContext(),
                        "Added \"" + reward.title + "\" to wishlist", Toast.LENGTH_SHORT).show();
                return true;
            } else if (id == R.id.popup_view_partner) {
                Toast.makeText(requireContext(),
                        "Partner: " + reward.partnerName, Toast.LENGTH_SHORT).show();
                return true;
            }
            return false;
        });
        popup.show();
    }

    // ── Transactions panel (RecyclerView + TransactionAdapter) ───────────────

    private void refreshTransactions(User user) {
        txList.clear();
        txList.addAll(repo.getUserTransactions(user.id));
        txAdapter.notifyDataSetChanged();
    }

    // ── Community Pool panel ─────────────────────────────────────────────────

    private void refreshDonate(User user, NumberFormat nf) {
        panelDonate.removeAllViews();
        List<CommunityCause> causes = repo.getCommunityCauses();

        for (CommunityCause c : causes) {
            View card = LayoutInflater.from(requireContext())
                    .inflate(R.layout.item_cause_card, panelDonate, false);

            TextView title   = card.findViewById(R.id.tv_cause_title);
            TextView desc    = card.findViewById(R.id.tv_cause_desc);
            ProgressBar pb   = card.findViewById(R.id.pb_cause_progress);
            TextView stats   = card.findViewById(R.id.tv_cause_stats);
            MaterialButton btnDonate = card.findViewById(R.id.btn_donate_cause);

            title.setText(c.title);
            desc.setText(c.description);
            int pct = c.goalCoins > 0
                    ? Math.min(100, (c.raisedCoins * 100) / c.goalCoins)
                    : 0;
            pb.setProgress(pct);
            stats.setText(nf.format(c.raisedCoins) + " / " + nf.format(c.goalCoins) + " Coins");
            btnDonate.setText("Donate " + c.unitCoins + " Coins");
            btnDonate.setEnabled(user.walletBalance >= c.unitCoins);
            btnDonate.setOnClickListener(v -> {
                if (repo.donateToCause(user.id, c.id, c.unitCoins)) {
                    Toast.makeText(requireContext(),
                            "Donated " + c.unitCoins + " CivicCoins to " + c.title + "!",
                            Toast.LENGTH_SHORT).show();
                    refreshAll();
                } else {
                    Toast.makeText(requireContext(), "Insufficient balance.", Toast.LENGTH_SHORT).show();
                }
            });
            panelDonate.addView(card);
        }
    }
}
