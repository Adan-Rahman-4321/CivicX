package com.civicx.app.ui;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;

/**
 * ViewPager2 adapter for the Leaderboards & Challenges screen.
 *
 * Assignment 3 requirements demonstrated here:
 *   ✅ Tab Navigation  — provides pages for TabLayout + ViewPager2
 *   ✅ Custom Adapter  — extends FragmentStateAdapter (a RecyclerView.Adapter subclass)
 *
 * Page 0 → LeaderboardTabFragment  (Rankings)
 * Page 1 → ChallengesTabFragment   (Community Challenges)
 */
public class LbChallengesPagerAdapter extends FragmentStateAdapter {

    private static final int PAGE_COUNT = 2;

    public LbChallengesPagerAdapter(@NonNull FragmentActivity activity) {
        super(activity);
    }

    @NonNull
    @Override
    public Fragment createFragment(int position) {
        if (position == 1) {
            return new ChallengesTabFragment();
        }
        return new LeaderboardTabFragment();
    }

    @Override
    public int getItemCount() {
        return PAGE_COUNT;
    }
}
