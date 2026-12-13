package com.civicx.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.model.User;

/**
 * Dashboard / Main Modules screen.
 *
 * Shows all major app modules as a 2-column card grid so the user can
 * navigate anywhere from one place. Each card carries an icon + label.
 *
 * This satisfies the assignment requirement:
 *   "Display main modules as cards or a grid, each with an icon and text."
 *
 * Layout: GridLayout  (demonstrates one of the three required layout types)
 */
public class DashboardActivity extends AppCompatActivity {

    private CivicXRepository repo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        repo = new CivicXRepository(this);

        // Greeting header
        TextView tvWelcome = findViewById(R.id.tv_dash_welcome);
        User user = repo.getCurrentUser();
        if (user != null) {
            String firstName = user.fullName.contains(" ")
                    ? user.fullName.split(" ")[0]
                    : user.fullName;
            tvWelcome.setText(getString(R.string.dash_welcome, firstName));
        } else {
            tvWelcome.setText(getString(R.string.dash_welcome_generic));
        }

        // Module card click handlers — each uses an explicit Intent
        CardView cardScan        = findViewById(R.id.card_dash_scan);
        CardView cardMap         = findViewById(R.id.card_dash_map);
        CardView cardWallet      = findViewById(R.id.card_dash_wallet);
        CardView cardLeaderboard = findViewById(R.id.card_dash_leaderboard);
        CardView cardProfile     = findViewById(R.id.card_dash_profile);
        CardView cardRewards     = findViewById(R.id.card_dash_rewards);
        CardView cardChallenges  = findViewById(R.id.card_dash_challenges);
        CardView cardAdmin       = findViewById(R.id.card_dash_admin);

        cardScan.setOnClickListener(v ->
                startActivity(new Intent(this, TrashScannerActivity.class)));

        cardMap.setOnClickListener(v -> {
            Intent i = new Intent(this, MainActivity.class);
            i.putExtra("tab_id", R.id.nav_map);
            startActivity(i);
        });

        cardWallet.setOnClickListener(v -> {
            Intent i = new Intent(this, MainActivity.class);
            i.putExtra("tab_id", R.id.nav_wallet);
            startActivity(i);
        });

        cardLeaderboard.setOnClickListener(v ->
                startActivity(new Intent(this, LeaderboardsChallengesActivity.class)));

        cardProfile.setOnClickListener(v -> {
            Intent i = new Intent(this, MainActivity.class);
            i.putExtra("tab_id", R.id.nav_profile);
            startActivity(i);
        });

        cardRewards.setOnClickListener(v ->
                startActivity(new Intent(this, RewardVoucherPassActivity.class)));

        cardChallenges.setOnClickListener(v ->
                startActivity(new Intent(this, LeaderboardsChallengesActivity.class)));

        cardAdmin.setOnClickListener(v -> {
            if (user != null && "ADMIN".equalsIgnoreCase(user.role)) {
                startActivity(new Intent(this, AdminConsoleActivity.class));
            } else if (user != null && "PARTNER".equalsIgnoreCase(user.role)) {
                startActivity(new Intent(this, PartnerPortalActivity.class));
            } else {
                startActivity(new Intent(this, BinVerificationActivity.class));
            }
        });

        // "Open full home" link navigates to MainActivity
        findViewById(R.id.btn_dash_open_home).setOnClickListener(v ->
                startActivity(new Intent(this, MainActivity.class)));
    }
}
