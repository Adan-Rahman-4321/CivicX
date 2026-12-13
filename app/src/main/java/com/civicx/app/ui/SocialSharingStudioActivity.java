package com.civicx.app.ui;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.backend.SocialCardRenderer;
import com.civicx.app.model.LeaderboardEntry;
import com.civicx.app.model.User;

import java.util.List;
import java.util.Map;

public class SocialSharingStudioActivity extends AppCompatActivity {

    private CivicXRepository repo;
    private TextView ptabCard, ptabRank, ptabImpact, tvExportConfirm;
    private ImageView ivPostPreview;
    private Bitmap currentBitmap;
    private String currentMode = "card";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_social_sharing_studio);

        repo = new CivicXRepository(this);
        ptabCard = findViewById(R.id.ptab_card);
        ptabRank = findViewById(R.id.ptab_rank);
        ptabImpact = findViewById(R.id.ptab_impact);
        ivPostPreview = findViewById(R.id.iv_post_preview);
        tvExportConfirm = findViewById(R.id.tv_export_confirm);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        ptabCard.setOnClickListener(v -> switchPost("card"));
        ptabRank.setOnClickListener(v -> switchPost("rank"));
        ptabImpact.setOnClickListener(v -> switchPost("impact"));

        String initialMode = getIntent().getStringExtra("post_mode");
        switchPost(initialMode != null ? initialMode : "card");

        findViewById(R.id.btn_share_external).setOnClickListener(v -> {
            if (currentBitmap == null) return;
            try {
                SocialCardRenderer.shareBitmap(this, currentBitmap,
                        "Check out my verified civic impact on CivicX!");
            } catch (Exception e) {
                Toast.makeText(this, "Could not launch share sheet: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btn_save_local).setOnClickListener(v -> {
            if (currentBitmap == null) return;
            try {
                String fname = "civicx_" + currentMode + "_" + System.currentTimeMillis() + ".png";
                SocialCardRenderer.saveBitmapToPictures(this, currentBitmap, fname);
                tvExportConfirm.setVisibility(View.VISIBLE);
                tvExportConfirm.setText("Saved " + fname + " to Pictures/CivicX.");
            } catch (Exception e) {
                Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void switchPost(String mode) {
        currentMode = mode;
        styleTab(ptabCard, "card".equals(mode));
        styleTab(ptabRank, "rank".equals(mode));
        styleTab(ptabImpact, "impact".equals(mode));

        User u = repo.getCurrentUser();
        if (u == null) {
            u = repo.signInDemoByRole("CITIZEN");
        }
        if (u == null) return;

        int rank = repo.getUserRank(u.id, "NEIGHBORHOOD");
        int weeklyCoins = u.civicScore;
        List<LeaderboardEntry> weekly = repo.getLeaderboard("WEEKLY", "NEIGHBORHOOD", "ALL", u.id);
        for (LeaderboardEntry e : weekly) {
            if (e.userId == u.id) {
                weeklyCoins = e.periodCoins;
                break;
            }
        }
        Map<String, Integer> kpis = repo.getAdminKpis();
        int totalActions = kpis.containsKey("verifiedActions") ? kpis.get("verifiedActions") : u.verifiedActionsCount;

        if ("card".equals(mode)) {
            currentBitmap = SocialCardRenderer.renderCardPost(u, rank);
        } else if ("rank".equals(mode)) {
            currentBitmap = SocialCardRenderer.renderLeaderboardPost(u, weeklyCoins, rank);
        } else {
            currentBitmap = SocialCardRenderer.renderImpactPost(totalActions, u.locationArea.replace(" District", ""));
        }
        ivPostPreview.setImageBitmap(currentBitmap);
        tvExportConfirm.setVisibility(View.GONE);
    }

    private void styleTab(TextView tv, boolean active) {
        tv.setBackgroundResource(active ? R.drawable.bg_segmented_active : 0);
        tv.setTextColor(ContextCompat.getColor(this,
                active ? R.color.civicx_on_surface : R.color.civicx_on_surface_variant));
    }
}
