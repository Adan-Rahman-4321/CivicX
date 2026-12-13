package com.civicx.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.model.Challenge;
import com.civicx.app.model.LeaderboardEntry;
import com.civicx.app.model.User;
import com.google.android.material.button.MaterialButton;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

public class LeaderboardsChallengesActivity extends AppCompatActivity {

    private CivicXRepository repo;
    private String currentPeriod = "WEEKLY";
    private String currentScope = "NEIGHBORHOOD";

    private TextView ptabDaily, ptabWeekly, ptabMonthly, ptabAlltime;
    private TextView scopeNeighborhood, scopeCity, scopeUniversity, scopeWorkplace, scopeFriends;
    private TextView tvLeagueBadge;
    private LinearLayout leaderboardContainer, challengesContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_leaderboards_challenges);

        repo = new CivicXRepository(this);
        tvLeagueBadge = findViewById(R.id.tv_league_badge);
        leaderboardContainer = findViewById(R.id.leaderboard_container);
        challengesContainer = findViewById(R.id.challenges_container);

        ptabDaily = findViewById(R.id.ptab_daily);
        ptabWeekly = findViewById(R.id.ptab_weekly);
        ptabMonthly = findViewById(R.id.ptab_monthly);
        ptabAlltime = findViewById(R.id.ptab_alltime);

        scopeNeighborhood = findViewById(R.id.scope_neighborhood);
        scopeCity = findViewById(R.id.scope_city);
        scopeUniversity = findViewById(R.id.scope_university);
        scopeWorkplace = findViewById(R.id.scope_workplace);
        scopeFriends = findViewById(R.id.scope_friends);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_verify_mission).setOnClickListener(v ->
                startActivity(new Intent(this, EventChallengeVerificationActivity.class)));

        ptabDaily.setOnClickListener(v -> setPeriod("DAILY"));
        ptabWeekly.setOnClickListener(v -> setPeriod("WEEKLY"));
        ptabMonthly.setOnClickListener(v -> setPeriod("MONTHLY"));
        ptabAlltime.setOnClickListener(v -> setPeriod("ALL_TIME"));

        scopeNeighborhood.setOnClickListener(v -> setScope("NEIGHBORHOOD"));
        scopeCity.setOnClickListener(v -> setScope("CITY"));
        scopeUniversity.setOnClickListener(v -> setScope("UNIVERSITY"));
        scopeWorkplace.setOnClickListener(v -> setScope("WORKPLACE"));
        scopeFriends.setOnClickListener(v -> setScope("FRIENDS"));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshView();
    }

    private void setPeriod(String period) {
        currentPeriod = period;
        styleTab(ptabDaily, "DAILY".equals(period));
        styleTab(ptabWeekly, "WEEKLY".equals(period));
        styleTab(ptabMonthly, "MONTHLY".equals(period));
        styleTab(ptabAlltime, "ALL_TIME".equals(period));
        refreshView();
    }

    private void setScope(String scope) {
        currentScope = scope;
        styleScope(scopeNeighborhood, "NEIGHBORHOOD".equals(scope));
        styleScope(scopeCity, "CITY".equals(scope));
        styleScope(scopeUniversity, "UNIVERSITY".equals(scope));
        styleScope(scopeWorkplace, "WORKPLACE".equals(scope));
        styleScope(scopeFriends, "FRIENDS".equals(scope));
        refreshView();
    }

    private void styleTab(TextView tv, boolean active) {
        tv.setBackgroundResource(active ? R.drawable.bg_segmented_active : 0);
        tv.setTextColor(ContextCompat.getColor(this,
                active ? R.color.civicx_on_surface : R.color.civicx_on_surface_variant));
    }

    private void styleScope(TextView tv, boolean active) {
        tv.setBackgroundResource(active ? R.drawable.bg_icon_primary : R.drawable.bg_pill_outlined);
        tv.setTextColor(ContextCompat.getColor(this,
                active ? R.color.civicx_on_primary : R.color.civicx_on_surface));
    }

    private void refreshView() {
        User me = repo.getCurrentUser();
        long uid = me != null ? me.id : 1L;
        if (me != null) {
            tvLeagueBadge.setText(me.tier + " League");
            scopeNeighborhood.setText(me.locationArea.replace(" District", ""));
        }

        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        leaderboardContainer.removeAllViews();
        List<LeaderboardEntry> entries = repo.getLeaderboard(currentPeriod, currentScope, "ALL", uid);
        for (int i = 0; i < entries.size(); i++) {
            LeaderboardEntry e = entries.get(i);
            View row = LayoutInflater.from(this).inflate(R.layout.item_leaderboard_row, leaderboardContainer, false);
            View divider = row.findViewById(R.id.divider_line);
            View root = row.findViewById(R.id.row_root);
            TextView rank = row.findViewById(R.id.tv_lb_rank);
            TextView name = row.findViewById(R.id.tv_lb_name);
            TextView meta = row.findViewById(R.id.tv_lb_meta);
            TextView score = row.findViewById(R.id.tv_lb_score);

            divider.setVisibility(i == 0 ? View.GONE : View.VISIBLE);
            rank.setText("#" + e.rank);
            name.setText(e.isCurrentUser ? e.fullName + " (You)" : e.fullName);
            meta.setText(e.tier + " Tier • " + e.streakCount + "d streak");
            score.setText(nf.format(e.periodCoins));

            if (e.isCurrentUser) {
                root.setBackgroundColor(ContextCompat.getColor(this, R.color.civicx_highlight_row));
                rank.setTextColor(ContextCompat.getColor(this, R.color.civicx_primary));
                name.setTextColor(ContextCompat.getColor(this, R.color.civicx_primary));
                score.setTextColor(ContextCompat.getColor(this, R.color.civicx_primary));
            } else if (e.rank == 1) {
                rank.setTextColor(ContextCompat.getColor(this, R.color.civicx_secondary));
            }
            leaderboardContainer.addView(row);
        }

        challengesContainer.removeAllViews();
        List<Challenge> challenges = repo.getChallengesForUser(uid);
        for (Challenge ch : challenges) {
            View card = LayoutInflater.from(this).inflate(R.layout.item_challenge_card, challengesContainer, false);
            TextView tag = card.findViewById(R.id.tv_ch_tag);
            TextView title = card.findViewById(R.id.tv_ch_title);
            TextView desc = card.findViewById(R.id.tv_ch_desc);
            TextView bonus = card.findViewById(R.id.tv_ch_bonus);
            ProgressBar bar = card.findViewById(R.id.pb_ch_bar);
            TextView prog = card.findViewById(R.id.tv_ch_progress);
            MaterialButton btn = card.findViewById(R.id.btn_ch_action);

            String statusTag = ch.completed ? "COMPLETED" : ch.joined ? "JOINED" : ch.sponsorName.toUpperCase(Locale.US);
            tag.setText(ch.scope.toUpperCase(Locale.US) + " • " + statusTag);
            title.setText(ch.title);
            desc.setText(ch.description);
            bonus.setText("+" + ch.bonusCoins);

            int pct = ch.targetCount > 0 ? Math.min(100, (ch.progressCount * 100) / ch.targetCount) : 0;
            bar.setProgress(pct);
            prog.setText(ch.progressCount + " / " + ch.targetCount + " verified");

            if (ch.completed) {
                btn.setText("Completed");
                btn.setEnabled(false);
            } else if (ch.joined && "PHOTO_REVIEW".equals(ch.verificationMode)) {
                btn.setText("Submit Photo Proof");
                btn.setOnClickListener(v -> {
                    Intent intent = new Intent(this, EventChallengeVerificationActivity.class);
                    intent.putExtra("mode", "photo");
                    intent.putExtra("challenge_id", ch.id);
                    startActivity(intent);
                });
            } else if (ch.joined) {
                btn.setText("Scan & Recycle to Progress");
                btn.setOnClickListener(v -> startActivity(new Intent(this, TrashScannerActivity.class)));
            } else {
                btn.setText("Join Challenge");
                btn.setOnClickListener(v -> {
                    if (me != null && repo.joinChallenge(me.id, ch.id)) {
                        Toast.makeText(this, "Joined " + ch.title + "!", Toast.LENGTH_SHORT).show();
                        refreshView();
                    }
                });
            }
            challengesContainer.addView(card);
        }
    }
}
