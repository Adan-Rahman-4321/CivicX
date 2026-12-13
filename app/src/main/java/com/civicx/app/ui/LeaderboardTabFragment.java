package com.civicx.app.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.model.LeaderboardEntry;
import com.civicx.app.model.User;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

/**
 * Tab fragment — Leaderboard standings.
 *
 * Assignment 3 requirements demonstrated here:
 *   ✅ Tab Navigation  — hosted inside TabLayout + ViewPager2
 *   ✅ Context Menu    — long-press on a row opens the context menu
 *   ✅ Data Source     — data loaded from SQLite via CivicXRepository
 */
public class LeaderboardTabFragment extends Fragment {

    private CivicXRepository repo;
    private String currentPeriod = "WEEKLY";
    private String currentScope  = "NEIGHBORHOOD";

    private TextView ptabDaily, ptabWeekly, ptabMonthly, ptabAlltime;
    private TextView scopeNeighborhood, scopeCity, scopeUniversity, scopeWorkplace, scopeFriends;
    private LinearLayout leaderboardContainer;

    // Holds the name of the last long-pressed entry for context menu
    private String contextMenuName = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_tab_leaderboard, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        repo = new CivicXRepository(requireContext());

        leaderboardContainer = view.findViewById(R.id.leaderboard_container);
        ptabDaily     = view.findViewById(R.id.ptab_daily);
        ptabWeekly    = view.findViewById(R.id.ptab_weekly);
        ptabMonthly   = view.findViewById(R.id.ptab_monthly);
        ptabAlltime   = view.findViewById(R.id.ptab_alltime);
        scopeNeighborhood = view.findViewById(R.id.scope_neighborhood);
        scopeCity         = view.findViewById(R.id.scope_city);
        scopeUniversity   = view.findViewById(R.id.scope_university);
        scopeWorkplace    = view.findViewById(R.id.scope_workplace);
        scopeFriends      = view.findViewById(R.id.scope_friends);

        ptabDaily.setOnClickListener(v   -> setPeriod("DAILY"));
        ptabWeekly.setOnClickListener(v  -> setPeriod("WEEKLY"));
        ptabMonthly.setOnClickListener(v -> setPeriod("MONTHLY"));
        ptabAlltime.setOnClickListener(v -> setPeriod("ALL_TIME"));

        scopeNeighborhood.setOnClickListener(v -> setScope("NEIGHBORHOOD"));
        scopeCity.setOnClickListener(v        -> setScope("CITY"));
        scopeUniversity.setOnClickListener(v  -> setScope("UNIVERSITY"));
        scopeWorkplace.setOnClickListener(v   -> setScope("WORKPLACE"));
        scopeFriends.setOnClickListener(v     -> setScope("FRIENDS"));

        // Register the container for the context menu so rows inherit it
        registerForContextMenu(leaderboardContainer);

        refreshLeaderboard();
    }

    // ── Context Menu ─────────────────────────────────────────────────────────

    @Override
    public void onCreateContextMenu(@NonNull android.view.ContextMenu menu,
                                    @NonNull View v,
                                    @Nullable android.view.ContextMenu.ContextMenuInfo menuInfo) {
        super.onCreateContextMenu(menu, v, menuInfo);
        menu.setHeaderTitle(contextMenuName.isEmpty() ? "Options" : contextMenuName);
        requireActivity().getMenuInflater()
                .inflate(R.menu.menu_leaderboard_context, menu);
    }

    /**
     * Handles context menu item selections.
     * Satisfies the "Context Menu for item-specific actions" requirement.
     */
    @Override
    public boolean onContextItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.ctx_view_profile) {
            Toast.makeText(requireContext(),
                    "Viewing profile of " + contextMenuName, Toast.LENGTH_SHORT).show();
            return true;
        }
        if (id == R.id.ctx_challenge) {
            Toast.makeText(requireContext(),
                    "Challenged " + contextMenuName + "!", Toast.LENGTH_SHORT).show();
            return true;
        }
        if (id == R.id.ctx_copy_name) {
            ClipboardManager cm = (ClipboardManager)
                    requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("name", contextMenuName));
            Toast.makeText(requireContext(), "Name copied.", Toast.LENGTH_SHORT).show();
            return true;
        }
        return super.onContextItemSelected(item);
    }

    // ── Data / UI helpers ────────────────────────────────────────────────────

    private void setPeriod(String period) {
        currentPeriod = period;
        styleTab(ptabDaily,   "DAILY".equals(period));
        styleTab(ptabWeekly,  "WEEKLY".equals(period));
        styleTab(ptabMonthly, "MONTHLY".equals(period));
        styleTab(ptabAlltime, "ALL_TIME".equals(period));
        refreshLeaderboard();
    }

    private void setScope(String scope) {
        currentScope = scope;
        styleScope(scopeNeighborhood, "NEIGHBORHOOD".equals(scope));
        styleScope(scopeCity,         "CITY".equals(scope));
        styleScope(scopeUniversity,   "UNIVERSITY".equals(scope));
        styleScope(scopeWorkplace,    "WORKPLACE".equals(scope));
        styleScope(scopeFriends,      "FRIENDS".equals(scope));
        refreshLeaderboard();
    }

    private void styleTab(TextView tv, boolean active) {
        tv.setBackgroundResource(active ? R.drawable.bg_segmented_active : 0);
        tv.setTextColor(ContextCompat.getColor(requireContext(),
                active ? R.color.civicx_on_surface : R.color.civicx_on_surface_variant));
    }

    private void styleScope(TextView tv, boolean active) {
        tv.setBackgroundResource(active ? R.drawable.bg_icon_primary : R.drawable.bg_pill_outlined);
        tv.setTextColor(ContextCompat.getColor(requireContext(),
                active ? R.color.civicx_on_primary : R.color.civicx_on_surface));
    }

    /**
     * Loads leaderboard data from SQLite and inflates rows.
     * Each row is long-clickable to trigger the Context Menu.
     */
    private void refreshLeaderboard() {
        User me = repo.getCurrentUser();
        long uid = me != null ? me.id : 1L;
        if (me != null)
            scopeNeighborhood.setText(me.locationArea.replace(" District", ""));

        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        leaderboardContainer.removeAllViews();

        List<LeaderboardEntry> entries =
                repo.getLeaderboard(currentPeriod, currentScope, "ALL", uid);

        for (int i = 0; i < entries.size(); i++) {
            LeaderboardEntry e = entries.get(i);
            View row = LayoutInflater.from(requireContext())
                    .inflate(R.layout.item_leaderboard_row, leaderboardContainer, false);

            View     divider = row.findViewById(R.id.divider_line);
            View     root    = row.findViewById(R.id.row_root);
            TextView rank    = row.findViewById(R.id.tv_lb_rank);
            TextView name    = row.findViewById(R.id.tv_lb_name);
            TextView meta    = row.findViewById(R.id.tv_lb_meta);
            TextView score   = row.findViewById(R.id.tv_lb_score);

            divider.setVisibility(i == 0 ? View.GONE : View.VISIBLE);
            rank.setText("#" + e.rank);
            name.setText(e.isCurrentUser ? e.fullName + " (You)" : e.fullName);
            meta.setText(e.tier + " Tier • " + e.streakCount + "d streak");
            score.setText(nf.format(e.periodCoins));

            if (e.isCurrentUser) {
                root.setBackgroundColor(ContextCompat.getColor(
                        requireContext(), R.color.civicx_highlight_row));
                rank.setTextColor(ContextCompat.getColor(requireContext(), R.color.civicx_primary));
                name.setTextColor(ContextCompat.getColor(requireContext(), R.color.civicx_primary));
                score.setTextColor(ContextCompat.getColor(requireContext(), R.color.civicx_primary));
            } else if (e.rank == 1) {
                rank.setTextColor(ContextCompat.getColor(
                        requireContext(), R.color.civicx_secondary));
            }

            // Long-press → save name → show context menu
            final String entryName = e.fullName;
            root.setLongClickable(true);
            root.setOnLongClickListener(v -> {
                contextMenuName = entryName;
                requireActivity().openContextMenu(leaderboardContainer);
                return true;
            });

            leaderboardContainer.addView(row);
        }
    }
}
