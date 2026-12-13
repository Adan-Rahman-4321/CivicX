package com.civicx.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.model.CommunityCause;
import com.civicx.app.model.RedemptionVoucher;
import com.civicx.app.model.RewardItem;
import com.civicx.app.model.User;
import com.civicx.app.model.WalletTransaction;
import com.google.android.material.button.MaterialButton;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

public class WalletFragment extends Fragment {

    private CivicXRepository repo;
    private TextView tvWalletPill, tvWalletBalance, tvWalletCivicId;
    private TextView tabMarketplace, tabHistory, tabDonate;
    private LinearLayout panelMarketplace, panelHistory, panelDonate;
    private String currentTab = "MARKETPLACE";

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

        tvWalletPill = view.findViewById(R.id.tv_wallet_pill);
        tvWalletBalance = view.findViewById(R.id.tv_wallet_balance);
        tvWalletCivicId = view.findViewById(R.id.tv_wallet_civic_id);
        tabMarketplace = view.findViewById(R.id.wtab_marketplace);
        tabHistory = view.findViewById(R.id.wtab_history);
        tabDonate = view.findViewById(R.id.wtab_donate);
        panelMarketplace = view.findViewById(R.id.wpanel_marketplace);
        panelHistory = view.findViewById(R.id.wpanel_history);
        panelDonate = view.findViewById(R.id.wpanel_donate);

        view.findViewById(R.id.btn_quick_redeem).setOnClickListener(v -> switchTab("MARKETPLACE"));
        view.findViewById(R.id.btn_quick_donate).setOnClickListener(v -> switchTab("DONATE"));
        tabMarketplace.setOnClickListener(v -> switchTab("MARKETPLACE"));
        tabHistory.setOnClickListener(v -> switchTab("HISTORY"));
        tabDonate.setOnClickListener(v -> switchTab("DONATE"));
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshAll();
    }

    private void switchTab(String tab) {
        currentTab = tab;
        styleTab(tabMarketplace, "MARKETPLACE".equals(tab));
        styleTab(tabHistory, "HISTORY".equals(tab));
        styleTab(tabDonate, "DONATE".equals(tab));

        panelMarketplace.setVisibility("MARKETPLACE".equals(tab) ? View.VISIBLE : View.GONE);
        panelHistory.setVisibility("HISTORY".equals(tab) ? View.VISIBLE : View.GONE);
        panelDonate.setVisibility("DONATE".equals(tab) ? View.VISIBLE : View.GONE);
    }

    private void styleTab(TextView tv, boolean active) {
        tv.setTextColor(ContextCompat.getColor(requireContext(),
                active ? R.color.civicx_primary : R.color.civicx_on_surface_variant));
    }

    private void refreshAll() {
        User user = repo.getCurrentUser();
        if (user == null) return;

        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        String bal = nf.format(user.walletBalance);
        tvWalletPill.setText(bal);
        tvWalletBalance.setText(bal);
        tvWalletCivicId.setText(user.civicId);

        // Marketplace rewards
        panelMarketplace.removeAllViews();
        List<RewardItem> rewards = repo.getActiveRewards();
        for (RewardItem r : rewards) {
            View card = LayoutInflater.from(requireContext()).inflate(R.layout.item_reward_card, panelMarketplace, false);
            TextView tvTitle = card.findViewById(R.id.tv_reward_title);
            TextView tvPartner = card.findViewById(R.id.tv_reward_partner);
            TextView tvCost = card.findViewById(R.id.tv_reward_cost);
            TextView tvDesc = card.findViewById(R.id.tv_reward_desc);
            TextView tvElig = card.findViewById(R.id.tv_reward_eligibility);
            MaterialButton btnRedeem = card.findViewById(R.id.btn_redeem_reward);

            tvTitle.setText(r.title);
            tvPartner.setText(r.partnerName + " • " + r.inventoryRemaining + " left");
            tvCost.setText(nf.format(r.coinCost));
            tvDesc.setText(r.description);

            boolean canAfford = user.walletBalance >= r.coinCost && r.inventoryRemaining > 0;
            tvElig.setText(r.inventoryRemaining <= 0 ? "Out of stock"
                    : canAfford ? "Sufficient balance" : "Need " + (r.coinCost - user.walletBalance) + " more coins");
            tvElig.setTextColor(ContextCompat.getColor(requireContext(),
                    canAfford ? R.color.civicx_success : R.color.civicx_error));

            btnRedeem.setText("Redeem " + r.coinCost + " Coins");
            btnRedeem.setEnabled(canAfford);
            btnRedeem.setOnClickListener(v -> {
                RedemptionVoucher voucher = repo.redeemReward(user.id, r.id);
                if (voucher == null) {
                    Toast.makeText(requireContext(), "Unable to redeem (insufficient balance, stock, or limit reached).", Toast.LENGTH_SHORT).show();
                    return;
                }
                refreshAll();
                Intent i = new Intent(requireContext(), RewardVoucherPassActivity.class);
                i.putExtra("voucher_id", voucher.id);
                startActivity(i);
            });
            panelMarketplace.addView(card);
        }

        // Active vouchers shortcut inside Transactions tab
        panelHistory.removeAllViews();
        List<RedemptionVoucher> vouchers = repo.getUserVouchers(user.id);
        for (RedemptionVoucher v : vouchers) {
            View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_transaction_row, panelHistory, false);
            TextView title = row.findViewById(R.id.tv_tx_title);
            TextView meta = row.findViewById(R.id.tv_tx_meta);
            TextView amount = row.findViewById(R.id.tv_tx_amount);
            title.setText("Voucher: " + v.rewardTitle);
            meta.setText(v.voucherCode + " • Tap to open QR pass");
            amount.setText("VIEW");
            amount.setTextColor(ContextCompat.getColor(requireContext(), R.color.civicx_primary));
            row.setOnClickListener(view -> {
                Intent i = new Intent(requireContext(), RewardVoucherPassActivity.class);
                i.putExtra("voucher_id", v.id);
                startActivity(i);
            });
            panelHistory.addView(row);
        }

        List<WalletTransaction> txs = repo.getUserTransactions(user.id);
        for (WalletTransaction tx : txs) {
            View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_transaction_row, panelHistory, false);
            TextView title = row.findViewById(R.id.tv_tx_title);
            TextView meta = row.findViewById(R.id.tv_tx_meta);
            TextView amount = row.findViewById(R.id.tv_tx_amount);
            title.setText(tx.title);
            meta.setText(tx.sourceDetail + " • " + CivicXRepository.formatRelativeTime(tx.createdAt));
            boolean isCredit = "CREDIT".equals(tx.txType);
            amount.setText((isCredit ? "+" : "-") + tx.amount);
            amount.setTextColor(ContextCompat.getColor(requireContext(),
                    isCredit ? R.color.civicx_success : R.color.civicx_secondary));
            panelHistory.addView(row);
        }

        // Community Pool Donations
        panelDonate.removeAllViews();
        List<CommunityCause> causes = repo.getCommunityCauses();
        for (CommunityCause c : causes) {
            View card = LayoutInflater.from(requireContext()).inflate(R.layout.item_cause_card, panelDonate, false);
            TextView title = card.findViewById(R.id.tv_cause_title);
            TextView desc = card.findViewById(R.id.tv_cause_desc);
            ProgressBar pb = card.findViewById(R.id.pb_cause_progress);
            TextView stats = card.findViewById(R.id.tv_cause_stats);
            MaterialButton btnDonate = card.findViewById(R.id.btn_donate_cause);

            title.setText(c.title);
            desc.setText(c.description);
            int pct = c.goalCoins > 0 ? Math.min(100, (c.raisedCoins * 100) / c.goalCoins) : 0;
            pb.setProgress(pct);
            stats.setText(nf.format(c.raisedCoins) + " / " + nf.format(c.goalCoins) + " Coins");
            btnDonate.setText("Donate " + c.unitCoins + " Coins");
            btnDonate.setEnabled(user.walletBalance >= c.unitCoins);
            btnDonate.setOnClickListener(v -> {
                if (repo.donateToCause(user.id, c.id, c.unitCoins)) {
                    Toast.makeText(requireContext(), "Donated " + c.unitCoins + " CivicCoins to " + c.title + "!", Toast.LENGTH_SHORT).show();
                    refreshAll();
                } else {
                    Toast.makeText(requireContext(), "Insufficient balance.", Toast.LENGTH_SHORT).show();
                }
            });
            panelDonate.addView(card);
        }

        switchTab(currentTab);
    }
}
