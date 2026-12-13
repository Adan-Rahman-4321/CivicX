package com.civicx.app.ui;

import android.os.Bundle;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.model.User;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;

/**
 * Assignment 3 — Tab Navigation screen.
 *
 * Requirements demonstrated here:
 *   ✅ Tab Navigation — TabLayout + ViewPager2 with two tabs:
 *      • "Rankings"   (LeaderboardTabFragment)
 *      • "Challenges" (ChallengesTabFragment)
 *   ✅ Custom Adapter — LbChallengesPagerAdapter (extends FragmentStateAdapter)
 *
 * Data flows from SQLite via CivicXRepository into the Fragments.
 * This Activity is the host container.
 */
public class LeaderboardsChallengesActivity extends AppCompatActivity {

    private static final String[] TAB_TITLES = {"Rankings", "Challenges"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_leaderboards_challenges);

        // Header
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        TextView tvLeagueBadge = findViewById(R.id.tv_league_badge);
        CivicXRepository repo = new CivicXRepository(this);
        User me = repo.getCurrentUser();
        if (me != null) {
            tvLeagueBadge.setText(me.tier + " League");
        }

        // TabLayout + ViewPager2 setup
        TabLayout tabLayout = findViewById(R.id.tab_layout_lb);
        ViewPager2 viewPager = findViewById(R.id.vp2_lb);

        LbChallengesPagerAdapter adapter = new LbChallengesPagerAdapter(this);
        viewPager.setAdapter(adapter);

        // Wire TabLayout to ViewPager2 using TabLayoutMediator
        new TabLayoutMediator(tabLayout, viewPager, new TabLayoutMediator.TabConfigurationStrategy() {
            @Override
            public void onConfigureTab(@NonNull TabLayout.Tab tab, int position) {
                tab.setText(TAB_TITLES[position]);
            }
        }).attach();
    }
}
