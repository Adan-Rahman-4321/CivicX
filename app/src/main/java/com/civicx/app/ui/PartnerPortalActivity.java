package com.civicx.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.model.Challenge;
import com.civicx.app.model.RewardItem;
import com.civicx.app.model.User;

import java.util.List;
import java.util.Map;

public class PartnerPortalActivity extends AppCompatActivity {

    private CivicXRepository repo;
    private String sponsorName = "Metro Transit CSR";
    private TextView tvChallengesCount, tvStockCount, tvImpactHeadline;
    private TextView ptabChallenges, ptabInventory, ptabImpactPost;
    private LinearLayout sponsorFormCard, pviewChallenges, pviewInventory, pviewImpactPost;
    private EditText etSponsorTitle, etSponsorBonus;
    private Spinner spinnerScope;
    private String activeTab = "CHALLENGES";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_partner_portal);

        repo = new CivicXRepository(this);
        User current = repo.getCurrentUser();
        if (current != null && "PARTNER".equalsIgnoreCase(current.role)) {
            sponsorName = current.fullName;
            ((TextView) findViewById(R.id.tv_partner_org)).setText(sponsorName + " • " + current.civicId);
        }

        tvChallengesCount = findViewById(R.id.tv_partner_challenges_count);
        tvStockCount = findViewById(R.id.tv_partner_stock_count);
        tvImpactHeadline = findViewById(R.id.tv_partner_impact_headline);

        ptabChallenges = findViewById(R.id.ptab_challenges);
        ptabInventory = findViewById(R.id.ptab_inventory);
        ptabImpactPost = findViewById(R.id.ptab_impact_post);

        sponsorFormCard = findViewById(R.id.sponsor_form_card);
        pviewChallenges = findViewById(R.id.pview_challenges);
        pviewInventory = findViewById(R.id.pview_inventory);
        pviewImpactPost = findViewById(R.id.pview_impact_post);

        etSponsorTitle = findViewById(R.id.et_sponsor_title);
        etSponsorBonus = findViewById(R.id.et_sponsor_bonus);
        spinnerScope = findViewById(R.id.spinner_sponsor_scope);

        ArrayAdapter<String> scopeAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item,
                new String[]{"City-wide", "Neighborhood", "University", "Personal"});
        scopeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerScope.setAdapter(scopeAdapter);

        findViewById(R.id.btn_back).setOnClickListener(v -> {
            if (current != null && "PARTNER".equalsIgnoreCase(current.role)) {
                repo.signInDemoByRole("CITIZEN");
                startActivity(new Intent(this, MainActivity.class));
            }
            finish();
        });

        findViewById(R.id.btn_open_sponsor_form).setOnClickListener(v ->
                sponsorFormCard.setVisibility(sponsorFormCard.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        findViewById(R.id.btn_close_sponsor_form).setOnClickListener(v ->
                sponsorFormCard.setVisibility(View.GONE));

        findViewById(R.id.btn_publish_challenge).setOnClickListener(v -> {
            String title = etSponsorTitle.getText().toString().trim();
            if (title.isEmpty()) {
                Toast.makeText(this, "Enter a challenge title.", Toast.LENGTH_SHORT).show();
                return;
            }
            int bonus = 250;
            try {
                bonus = Integer.parseInt(etSponsorBonus.getText().toString().trim());
            } catch (Exception ignored) {
            }
            String scope = String.valueOf(spinnerScope.getSelectedItem());
            repo.createSponsoredChallenge(title, scope, sponsorName, 10, bonus, "Ends Dec 31");
            etSponsorTitle.setText("");
            sponsorFormCard.setVisibility(View.GONE);
            Toast.makeText(this, "Sponsored challenge published & citizens notified!", Toast.LENGTH_SHORT).show();
            refreshPortal();
        });

        ptabChallenges.setOnClickListener(v -> switchTab("CHALLENGES"));
        ptabInventory.setOnClickListener(v -> switchTab("INVENTORY"));
        ptabImpactPost.setOnClickListener(v -> switchTab("IMPACT"));

        findViewById(R.id.btn_share_partner_impact).setOnClickListener(v -> {
            Intent i = new Intent(this, SocialSharingStudioActivity.class);
            i.putExtra("post_mode", "impact");
            startActivity(i);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshPortal();
    }

    private void switchTab(String tab) {
        activeTab = tab;
        styleTab(ptabChallenges, "CHALLENGES".equals(tab));
        styleTab(ptabInventory, "INVENTORY".equals(tab));
        styleTab(ptabImpactPost, "IMPACT".equals(tab));

        pviewChallenges.setVisibility("CHALLENGES".equals(tab) ? View.VISIBLE : View.GONE);
        pviewInventory.setVisibility("INVENTORY".equals(tab) ? View.VISIBLE : View.GONE);
        pviewImpactPost.setVisibility("IMPACT".equals(tab) ? View.VISIBLE : View.GONE);
    }

    private void styleTab(TextView tv, boolean active) {
        tv.setBackgroundResource(active ? R.drawable.bg_segmented_active : 0);
        tv.setTextColor(ContextCompat.getColor(this,
                active ? R.color.civicx_on_surface : R.color.civicx_on_surface_variant));
    }

    private void refreshPortal() {
        User current = repo.getCurrentUser();
        long uid = current != null ? current.id : 1L;
        List<Challenge> challenges = repo.getChallengesForUser(uid);
        List<RewardItem> rewards = repo.getActiveRewards();

        tvChallengesCount.setText(String.valueOf(challenges.size()));
        int totalStock = 0;
        for (RewardItem r : rewards) totalStock += r.inventoryRemaining;
        tvStockCount.setText(String.valueOf(totalStock));

        Map<String, Integer> kpis = repo.getAdminKpis();
        tvImpactHeadline.setText(kpis.get("verifiedActions") + " Verified Recycling Actions Sponsored");

        pviewChallenges.removeAllViews();
        for (Challenge ch : challenges) {
            View row = LayoutInflater.from(this).inflate(R.layout.item_transaction_row, pviewChallenges, false);
            ((TextView) row.findViewById(R.id.tv_tx_title)).setText(ch.title);
            ((TextView) row.findViewById(R.id.tv_tx_meta)).setText(ch.scope + " • " + ch.participantsCount + " joined • " + ch.sponsorName);
            TextView bonus = row.findViewById(R.id.tv_tx_amount);
            bonus.setText("+" + ch.bonusCoins + " Coins");
            bonus.setTextColor(ContextCompat.getColor(this, R.color.civicx_secondary));
            pviewChallenges.addView(row);
        }

        pviewInventory.removeAllViews();
        for (RewardItem r : rewards) {
            View row = LayoutInflater.from(this).inflate(R.layout.item_transaction_row, pviewInventory, false);
            ((TextView) row.findViewById(R.id.tv_tx_title)).setText(r.title);
            ((TextView) row.findViewById(R.id.tv_tx_meta)).setText(r.partnerName + " • " + r.inventoryRemaining + " left • Limit " + r.perUserLimit + "/user (Tap to edit)");
            TextView cost = row.findViewById(R.id.tv_tx_amount);
            cost.setText(r.coinCost + " Coins");
            cost.setTextColor(ContextCompat.getColor(this, R.color.civicx_primary));
            row.setOnClickListener(v -> showEditInventoryDialog(r));
            pviewInventory.addView(row);
        }

        switchTab(activeTab);
    }

    private void showEditInventoryDialog(RewardItem r) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (16 * getResources().getDisplayMetrics().density);
        layout.setPadding(p, p, p, 0);

        EditText etCost = new EditText(this);
        etCost.setHint("Coin Cost");
        etCost.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etCost.setText(String.valueOf(r.coinCost));

        EditText etStock = new EditText(this);
        etStock.setHint("Inventory Remaining");
        etStock.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etStock.setText(String.valueOf(r.inventoryRemaining));

        layout.addView(etCost);
        layout.addView(etStock);

        new AlertDialog.Builder(this)
                .setTitle("Configure " + r.title)
                .setView(layout)
                .setPositiveButton("Save", (d, w) -> {
                    try {
                        int cost = Integer.parseInt(etCost.getText().toString().trim());
                        int stock = Integer.parseInt(etStock.getText().toString().trim());
                        repo.updateRewardInventory(r.id, cost, stock, r.perUserLimit, sponsorName);
                        refreshPortal();
                    } catch (NumberFormatException ignored) {
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
