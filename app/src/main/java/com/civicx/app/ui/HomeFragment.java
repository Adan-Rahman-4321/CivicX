package com.civicx.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.backend.GeoUtils;
import com.civicx.app.model.AppNotification;
import com.civicx.app.model.Challenge;
import com.civicx.app.model.CivicBin;
import com.civicx.app.model.User;
import com.civicx.app.model.WalletTransaction;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

public class HomeFragment extends Fragment {

    private CivicXRepository repo;
    private TextView tvHeaderBalance, tvNotifBadge, tvGreeting, tvTierHeadline, tvStreakPill;
    private TextView tvHeroScore, tvHeroAreaLabel, tvHeroRank, tvHeroDailyCap;
    private TextView tvChTitle, tvChSubtitle, tvChBonus, tvChCount, tvChPercent;
    private ProgressBar pbChProgress;
    private TextView tvNearestBinName, tvNearestBinMeta;
    private LinearLayout notifPanel, notifListContainer, recentActionsContainer;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_citizen_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        repo = new CivicXRepository(requireContext());

        tvHeaderBalance = view.findViewById(R.id.tv_header_balance);
        tvNotifBadge = view.findViewById(R.id.tv_notif_badge);
        tvGreeting = view.findViewById(R.id.tv_greeting);
        tvTierHeadline = view.findViewById(R.id.tv_tier_headline);
        tvStreakPill = view.findViewById(R.id.tv_streak_pill);
        tvHeroScore = view.findViewById(R.id.tv_hero_score);
        tvHeroAreaLabel = view.findViewById(R.id.tv_hero_area_label);
        tvHeroRank = view.findViewById(R.id.tv_hero_rank);
        tvHeroDailyCap = view.findViewById(R.id.tv_hero_daily_cap);
        tvChTitle = view.findViewById(R.id.tv_ch_title);
        tvChSubtitle = view.findViewById(R.id.tv_ch_subtitle);
        tvChBonus = view.findViewById(R.id.tv_ch_bonus);
        tvChCount = view.findViewById(R.id.tv_ch_count);
        tvChPercent = view.findViewById(R.id.tv_ch_percent);
        pbChProgress = view.findViewById(R.id.pb_ch_progress);
        tvNearestBinName = view.findViewById(R.id.tv_nearest_bin_name);
        tvNearestBinMeta = view.findViewById(R.id.tv_nearest_bin_meta);
        notifPanel = view.findViewById(R.id.notif_panel);
        notifListContainer = view.findViewById(R.id.notif_list_container);
        recentActionsContainer = view.findViewById(R.id.recent_actions_container);

        view.findViewById(R.id.pill_balance).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToTab(R.id.nav_wallet);
            }
        });

        view.findViewById(R.id.btn_notifications).setOnClickListener(v -> {
            boolean show = notifPanel.getVisibility() != View.VISIBLE;
            notifPanel.setVisibility(show ? View.VISIBLE : View.GONE);
        });

        view.findViewById(R.id.btn_dismiss_notifs).setOnClickListener(v -> {
            User u = repo.getCurrentUser();
            if (u != null) repo.markAllNotificationsRead(u.id);
            notifPanel.setVisibility(View.GONE);
            bindData();
        });

        view.findViewById(R.id.btn_home_scan).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), TrashScannerActivity.class)));

        view.findViewById(R.id.btn_home_verify_bin).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), BinVerificationActivity.class)));

        view.findViewById(R.id.btn_view_all_challenges).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), LeaderboardsChallengesActivity.class)));
        view.findViewById(R.id.card_active_challenge).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), LeaderboardsChallengesActivity.class)));

        View.OnClickListener openMap = v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToTab(R.id.nav_map);
            }
        };
        view.findViewById(R.id.btn_open_map).setOnClickListener(openMap);
        view.findViewById(R.id.card_nearest_bin).setOnClickListener(openMap);
    }

    @Override
    public void onResume() {
        super.onResume();
        bindData();
    }

    private void bindData() {
        User user = repo.getCurrentUser();
        if (user == null) return;

        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        tvHeaderBalance.setText(nf.format(user.walletBalance));

        String firstName = user.fullName.split(" ")[0];
        tvGreeting.setText("Good day, " + firstName);
        tvTierHeadline.setText(user.tier + " Tier Citizen");
        tvStreakPill.setText(user.streakCount + "d streak");
        tvHeroScore.setText(nf.format(user.civicScore));

        String shortArea = user.locationArea.replace(" District", "");
        tvHeroAreaLabel.setText(shortArea);
        int rank = repo.getUserRank(user.id, "NEIGHBORHOOD");
        tvHeroRank.setText("#" + rank);

        int usedToday = repo.getActionsUsedToday(user.id);
        int cap = repo.getConfigInt("daily_action_cap", 10);
        tvHeroDailyCap.setText(usedToday + " / " + cap);

        // Unread notification badge
        int unread = repo.getUnreadNotificationCount(user.id);
        if (unread > 0) {
            tvNotifBadge.setVisibility(View.VISIBLE);
            tvNotifBadge.setText(String.valueOf(unread));
        } else {
            tvNotifBadge.setVisibility(View.GONE);
        }

        // Notification drawer items
        notifListContainer.removeAllViews();
        List<AppNotification> notifs = repo.getUserNotifications(user.id);
        int maxNotifs = Math.min(4, notifs.size());
        for (int i = 0; i < maxNotifs; i++) {
            AppNotification n = notifs.get(i);
            View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_notification_row, notifListContainer, false);
            ImageView icon = row.findViewById(R.id.iv_notif_icon);
            TextView msg = row.findViewById(R.id.tv_notif_msg);
            TextView ts = row.findViewById(R.id.tv_notif_time);
            msg.setText(n.message);
            ts.setText(CivicXRepository.formatRelativeTime(n.createdAt));
            if ("STREAK_RISK".equals(n.notifType)) {
                icon.setImageResource(R.drawable.ic_flame);
                icon.setColorFilter(ContextCompat.getColor(requireContext(), R.color.civicx_warning));
            } else {
                icon.setImageResource(R.drawable.ic_check_circle);
                icon.setColorFilter(ContextCompat.getColor(requireContext(), R.color.civicx_success));
            }
            notifListContainer.addView(row);
        }

        // Active challenge
        List<Challenge> challenges = repo.getChallengesForUser(user.id);
        Challenge active = null;
        for (Challenge ch : challenges) {
            if (ch.joined && !ch.completed) {
                active = ch;
                break;
            }
        }
        if (active == null && !challenges.isEmpty()) active = challenges.get(0);
        if (active != null) {
            tvChTitle.setText(active.title);
            tvChSubtitle.setText(active.description);
            tvChBonus.setText("+" + active.bonusCoins + " Coins");
            int pct = active.targetCount > 0 ? Math.min(100, (active.progressCount * 100) / active.targetCount) : 0;
            pbChProgress.setProgress(pct);
            tvChCount.setText(active.progressCount + " / " + active.targetCount + " verified");
            tvChPercent.setText(pct + "% complete");
        }

        // Nearest bin
        List<CivicBin> bins = repo.getActiveBins();
        if (!bins.isEmpty()) {
            CivicBin nearest = bins.get(0);
            double minD = Double.MAX_VALUE;
            for (CivicBin b : bins) {
                double d = GeoUtils.haversineMeters(
                        CivicXRepository.DEFAULT_USER_LAT, CivicXRepository.DEFAULT_USER_LNG,
                        b.latitude, b.longitude);
                if (d < minD) {
                    minD = d;
                    nearest = b;
                }
            }
            tvNearestBinName.setText(nearest.name);
            tvNearestBinMeta.setText(GeoUtils.formatDistance(minD) + " • " + nearest.acceptedCategories);
        }

        // Recent verified actions
        recentActionsContainer.removeAllViews();
        List<WalletTransaction> txs = repo.getUserTransactions(user.id);
        int shown = 0;
        for (WalletTransaction tx : txs) {
            if (!"CREDIT".equals(tx.txType)) continue;
            if (shown >= 3) break;
            View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_recent_action_row, recentActionsContainer, false);
            TextView tvTitle = row.findViewById(R.id.tv_action_title);
            TextView tvMeta = row.findViewById(R.id.tv_action_meta);
            TextView tvAmount = row.findViewById(R.id.tv_action_amount);
            View divider = row.findViewById(R.id.divider_line);
            tvTitle.setText(tx.title);
            tvMeta.setText(tx.sourceDetail + " • " + CivicXRepository.formatRelativeTime(tx.createdAt));
            tvAmount.setText("+" + tx.amount);
            divider.setVisibility(shown == 0 ? View.GONE : View.VISIBLE);
            recentActionsContainer.addView(row);
            shown++;
        }
    }
}
