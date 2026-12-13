package com.civicx.app.ui;

import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.model.User;

import java.text.NumberFormat;
import java.util.Locale;

public class ProfileFragment extends Fragment {

    private CivicXRepository repo;
    private TextView tvName, tvCivicId, tvTier, tvScore, tvActions, tvStreak, tvNextTier;
    private TextView tvRankAreaLabel, tvRankAreaVal, tvRankCityVal;
    private SwitchCompat swPush, swEmail;
    private boolean bindingPrefs = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_civiccard_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        repo = new CivicXRepository(requireContext());

        tvName = view.findViewById(R.id.tv_profile_name);
        tvCivicId = view.findViewById(R.id.tv_profile_civic_id);
        tvTier = view.findViewById(R.id.tv_profile_tier);
        tvScore = view.findViewById(R.id.tv_profile_score);
        tvActions = view.findViewById(R.id.tv_profile_actions);
        tvStreak = view.findViewById(R.id.tv_profile_streak);
        tvNextTier = view.findViewById(R.id.tv_next_tier_hint);
        tvRankAreaLabel = view.findViewById(R.id.tv_rank_area_label);
        tvRankAreaVal = view.findViewById(R.id.tv_rank_area_val);
        tvRankCityVal = view.findViewById(R.id.tv_rank_city_val);
        swPush = view.findViewById(R.id.sw_push_notifs);
        swEmail = view.findViewById(R.id.sw_email_notifs);

        view.findViewById(R.id.btn_sign_out).setOnClickListener(v -> {
            repo.getSessionManager().clearSession();
            Intent i = new Intent(requireContext(), SignInActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
        });

        view.findViewById(R.id.btn_toggle_theme).setOnClickListener(v -> {
            int nightFlags = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            boolean currentlyNight = nightFlags == Configuration.UI_MODE_NIGHT_YES;
            repo.getSessionManager().setThemeMode(currentlyNight ? 0 : 1);
        });

        view.findViewById(R.id.btn_share_card).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), SocialSharingStudioActivity.class)));

        View.OnClickListener openLb = v ->
                startActivity(new Intent(requireContext(), LeaderboardsChallengesActivity.class));
        view.findViewById(R.id.card_rank_area).setOnClickListener(openLb);
        view.findViewById(R.id.card_rank_city).setOnClickListener(openLb);
        view.findViewById(R.id.btn_open_leaderboards).setOnClickListener(openLb);

        view.findViewById(R.id.btn_edit_profile_log).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), EditProfileActivity.class)));

        view.findViewById(R.id.btn_open_admin_console).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AdminConsoleActivity.class)));

        view.findViewById(R.id.btn_open_partner_portal).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), PartnerPortalActivity.class)));

        swPush.setOnCheckedChangeListener((btn, isChecked) -> saveNotifPrefs());
        swEmail.setOnCheckedChangeListener((btn, isChecked) -> saveNotifPrefs());
    }

    @Override
    public void onResume() {
        super.onResume();
        bindProfile();
    }

    private void saveNotifPrefs() {
        if (bindingPrefs) return;
        User u = repo.getCurrentUser();
        if (u != null) {
            repo.updateNotificationPreferences(u.id, swPush.isChecked(), swEmail.isChecked());
            Toast.makeText(requireContext(), "Notification preferences saved.", Toast.LENGTH_SHORT).show();
        }
    }

    private void bindProfile() {
        User u = repo.getCurrentUser();
        if (u == null) return;

        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        String shortArea = u.locationArea.replace(" District", "");

        tvName.setText(u.fullName);
        tvCivicId.setText(u.civicId + " • " + shortArea);
        tvTier.setText(u.tier + " Tier");
        tvScore.setText(nf.format(u.civicScore));
        tvActions.setText(nf.format(u.verifiedActionsCount));
        tvStreak.setText(u.streakCount + "d");

        int toNext = u.coinsToNextTier();
        if (toNext > 0) {
            tvNextTier.setText(nf.format(toNext) + " coins to " + u.nextTierName());
        } else {
            tvNextTier.setText("Highest Diamond Tier unlocked");
        }

        tvRankAreaLabel.setText(shortArea + " Rank");
        tvRankAreaVal.setText("#" + repo.getUserRank(u.id, "NEIGHBORHOOD"));
        tvRankCityVal.setText("#" + repo.getUserRank(u.id, "CITY"));

        bindingPrefs = true;
        swPush.setChecked(u.pushEnabled);
        swEmail.setChecked(u.emailEnabled);
        bindingPrefs = false;
    }
}
