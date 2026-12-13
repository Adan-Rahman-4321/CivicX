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
import androidx.fragment.app.Fragment;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.model.Challenge;
import com.civicx.app.model.User;
import com.google.android.material.button.MaterialButton;

import java.util.List;
import java.util.Locale;

/**
 * Tab fragment — Community Challenges.
 *
 * Assignment 3 requirements demonstrated here:
 *   ✅ Tab Navigation — hosted inside TabLayout + ViewPager2
 *   ✅ Data Source    — data loaded from SQLite via CivicXRepository
 */
public class ChallengesTabFragment extends Fragment {

    private CivicXRepository repo;
    private LinearLayout challengesContainer;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_tab_challenges, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        repo = new CivicXRepository(requireContext());

        challengesContainer = view.findViewById(R.id.challenges_container);

        view.findViewById(R.id.btn_verify_mission).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), EventChallengeVerificationActivity.class)));

        refreshChallenges();
    }

    /**
     * Loads challenge data from SQLite and inflates challenge cards.
     */
    private void refreshChallenges() {
        User me = repo.getCurrentUser();
        long uid = me != null ? me.id : 1L;

        challengesContainer.removeAllViews();
        List<Challenge> challenges = repo.getChallengesForUser(uid);

        for (Challenge ch : challenges) {
            View card = LayoutInflater.from(requireContext())
                    .inflate(R.layout.item_challenge_card, challengesContainer, false);

            TextView tag   = card.findViewById(R.id.tv_ch_tag);
            TextView title = card.findViewById(R.id.tv_ch_title);
            TextView desc  = card.findViewById(R.id.tv_ch_desc);
            TextView bonus = card.findViewById(R.id.tv_ch_bonus);
            ProgressBar bar = card.findViewById(R.id.pb_ch_bar);
            TextView prog  = card.findViewById(R.id.tv_ch_progress);
            MaterialButton btn = card.findViewById(R.id.btn_ch_action);

            String statusTag = ch.completed ? "COMPLETED"
                    : ch.joined ? "JOINED"
                    : ch.sponsorName.toUpperCase(Locale.US);
            tag.setText(ch.scope.toUpperCase(Locale.US) + " • " + statusTag);
            title.setText(ch.title);
            desc.setText(ch.description);
            bonus.setText("+" + ch.bonusCoins);

            int pct = ch.targetCount > 0
                    ? Math.min(100, (ch.progressCount * 100) / ch.targetCount)
                    : 0;
            bar.setProgress(pct);
            prog.setText(ch.progressCount + " / " + ch.targetCount + " verified");

            if (ch.completed) {
                btn.setText("Completed");
                btn.setEnabled(false);
            } else if (ch.joined && "PHOTO_REVIEW".equals(ch.verificationMode)) {
                btn.setText("Submit Photo Proof");
                btn.setOnClickListener(v -> {
                    Intent intent = new Intent(requireContext(), EventChallengeVerificationActivity.class);
                    intent.putExtra("mode", "photo");
                    intent.putExtra("challenge_id", ch.id);
                    startActivity(intent);
                });
            } else if (ch.joined) {
                btn.setText("Scan & Recycle to Progress");
                btn.setOnClickListener(v ->
                        startActivity(new Intent(requireContext(), TrashScannerActivity.class)));
            } else {
                btn.setText("Join Challenge");
                btn.setOnClickListener(v -> {
                    if (me != null && repo.joinChallenge(me.id, ch.id)) {
                        Toast.makeText(requireContext(),
                                "Joined " + ch.title + "!", Toast.LENGTH_SHORT).show();
                        refreshChallenges();
                    }
                });
            }

            challengesContainer.addView(card);
        }
    }
}
