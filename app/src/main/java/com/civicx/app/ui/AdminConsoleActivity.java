package com.civicx.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.model.AuditLogEntry;
import com.civicx.app.model.CivicBin;
import com.civicx.app.model.DumpingReport;
import com.civicx.app.model.User;
import com.civicx.app.model.VerificationEvent;
import com.civicx.app.model.WasteCategory;
import com.google.android.material.button.MaterialButton;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AdminConsoleActivity extends AppCompatActivity {

    private CivicXRepository repo;
    private String moderatorName = "S. Patel";
    private TextView tvKpiActions, tvKpiCitizens, tvKpiFlagged, tvKpiDumping;
    private TextView atabModeration, atabConfig, atabAudit;
    private LinearLayout aviewModeration, aviewConfig, aviewAudit;
    private LinearLayout flaggedContainer, dumpingContainer, binsContainer, coinsContainer, usersContainer, auditContainer;
    private String activeTab = "MODERATION";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_console);

        repo = new CivicXRepository(this);
        User current = repo.getCurrentUser();
        if (current != null && "ADMIN".equalsIgnoreCase(current.role)) {
            moderatorName = current.fullName;
        }
        ((TextView) findViewById(R.id.tv_admin_moderator)).setText("Moderator: " + moderatorName + " • Municipal Ops");

        tvKpiActions = findViewById(R.id.tv_kpi_actions);
        tvKpiCitizens = findViewById(R.id.tv_kpi_citizens);
        tvKpiFlagged = findViewById(R.id.tv_kpi_flagged);
        tvKpiDumping = findViewById(R.id.tv_kpi_dumping);

        atabModeration = findViewById(R.id.atab_moderation);
        atabConfig = findViewById(R.id.atab_config);
        atabAudit = findViewById(R.id.atab_audit);

        aviewModeration = findViewById(R.id.aview_moderation);
        aviewConfig = findViewById(R.id.aview_config);
        aviewAudit = findViewById(R.id.aview_audit);

        flaggedContainer = findViewById(R.id.flagged_events_container);
        dumpingContainer = findViewById(R.id.dumping_queue_container);
        binsContainer = findViewById(R.id.admin_bins_container);
        coinsContainer = findViewById(R.id.admin_coins_container);
        usersContainer = findViewById(R.id.admin_users_container);
        auditContainer = findViewById(R.id.admin_audit_container);

        findViewById(R.id.btn_back).setOnClickListener(v -> {
            if (current != null && "ADMIN".equalsIgnoreCase(current.role)) {
                repo.signInDemoByRole("CITIZEN");
                startActivity(new Intent(this, MainActivity.class));
            }
            finish();
        });

        findViewById(R.id.btn_add_bin).setOnClickListener(v -> showAddBinDialog());
        atabModeration.setOnClickListener(v -> switchTab("MODERATION"));
        atabConfig.setOnClickListener(v -> switchTab("CONFIG"));
        atabAudit.setOnClickListener(v -> switchTab("AUDIT"));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAdminData();
    }

    private void switchTab(String tab) {
        activeTab = tab;
        styleTab(atabModeration, "MODERATION".equals(tab));
        styleTab(atabConfig, "CONFIG".equals(tab));
        styleTab(atabAudit, "AUDIT".equals(tab));

        aviewModeration.setVisibility("MODERATION".equals(tab) ? View.VISIBLE : View.GONE);
        aviewConfig.setVisibility("CONFIG".equals(tab) ? View.VISIBLE : View.GONE);
        aviewAudit.setVisibility("AUDIT".equals(tab) ? View.VISIBLE : View.GONE);
    }

    private void styleTab(TextView tv, boolean active) {
        tv.setBackgroundResource(active ? R.drawable.bg_segmented_active : 0);
        tv.setTextColor(ContextCompat.getColor(this,
                active ? R.color.civicx_on_surface : R.color.civicx_on_surface_variant));
    }

    private void refreshAdminData() {
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        Map<String, Integer> kpis = repo.getAdminKpis();
        tvKpiActions.setText(nf.format(kpis.get("verifiedActions")));
        tvKpiCitizens.setText(nf.format(kpis.get("activeCitizens")));
        tvKpiFlagged.setText(String.valueOf(kpis.get("flaggedQueue")));
        tvKpiDumping.setText(String.valueOf(kpis.get("dumpingReports")));

        // 1. Flagged events queue
        flaggedContainer.removeAllViews();
        List<VerificationEvent> flagged = repo.getFlaggedVerificationEvents();
        if (flagged.isEmpty()) {
            flaggedContainer.addView(makeEmptyNote("No flagged verification events pending review."));
        } else {
            for (VerificationEvent ve : flagged) {
                View row = LayoutInflater.from(this).inflate(R.layout.item_flagged_event_row, flaggedContainer, false);
                ((TextView) row.findViewById(R.id.tv_flag_civic_id)).setText(ve.userCivicId + " • " + ve.eventCode);
                ((TextView) row.findViewById(R.id.tv_flag_reason)).setText(ve.flagReason != null ? ve.flagReason : "Review Needed");
                String target = ve.binName != null ? ve.binName : ve.eventType;
                ((TextView) row.findViewById(R.id.tv_flag_detail)).setText(target + " (+" + ve.coinsAwarded + " CivicCoins)");

                row.findViewById(R.id.btn_flag_approve).setOnClickListener(v -> {
                    repo.decideFlaggedEvent(ve.id, true, moderatorName);
                    Toast.makeText(this, "Approved " + ve.eventCode + " & credited coins!", Toast.LENGTH_SHORT).show();
                    refreshAdminData();
                });
                row.findViewById(R.id.btn_flag_reject).setOnClickListener(v -> {
                    repo.decideFlaggedEvent(ve.id, false, moderatorName);
                    Toast.makeText(this, "Rejected " + ve.eventCode + ".", Toast.LENGTH_SHORT).show();
                    refreshAdminData();
                });
                flaggedContainer.addView(row);
            }
        }

        // 2. Illegal dumping reports queue
        dumpingContainer.removeAllViews();
        List<DumpingReport> reports = repo.getDumpingReports();
        for (DumpingReport r : reports) {
            View row = LayoutInflater.from(this).inflate(R.layout.item_dumping_admin_row, dumpingContainer, false);
            ((TextView) row.findViewById(R.id.tv_dump_title)).setText("Dumping Report " + r.reportCode);
            ((TextView) row.findViewById(R.id.tv_dump_status)).setText(r.status);
            ((TextView) row.findViewById(R.id.tv_dump_location)).setText("Location: " + r.locationLabel
                    + " • " + String.format(Locale.US, "%.4f, %.4f", r.latitude, r.longitude));
            ((TextView) row.findViewById(R.id.tv_dump_reporter)).setText("Reporter: " + r.reporterCivicId + " (" + r.reporterName + ")");

            MaterialButton btnEscalate = row.findViewById(R.id.btn_dump_escalate);
            MaterialButton btnDismiss = row.findViewById(R.id.btn_dump_dismiss);
            boolean pending = "PENDING".equals(r.status);
            btnEscalate.setEnabled(pending);
            btnDismiss.setEnabled(pending);
            btnEscalate.setOnClickListener(v -> {
                repo.decideDumpingReport(r.id, "ESCALATED", moderatorName);
                Toast.makeText(this, "Crew escalated & reporter awarded +30 Coins!", Toast.LENGTH_SHORT).show();
                refreshAdminData();
            });
            btnDismiss.setOnClickListener(v -> {
                repo.decideDumpingReport(r.id, "REJECTED", moderatorName);
                refreshAdminData();
            });
            dumpingContainer.addView(row);
        }

        // 3. Bins management (FR-10.1)
        binsContainer.removeAllViews();
        for (CivicBin b : repo.getBins(false)) {
            View card = LayoutInflater.from(this).inflate(R.layout.item_transaction_row, binsContainer, false);
            ((TextView) card.findViewById(R.id.tv_tx_title)).setText(b.name + " (" + b.binCode + ")");
            ((TextView) card.findViewById(R.id.tv_tx_meta)).setText(b.acceptedCategories + " • " + b.binType);
            TextView action = card.findViewById(R.id.tv_tx_amount);
            action.setText(b.isActive ? "ACTIVE" : "INACTIVE");
            action.setTextColor(ContextCompat.getColor(this,
                    b.isActive ? R.color.civicx_success : R.color.civicx_error));
            card.setOnClickListener(v -> {
                repo.toggleBinActive(b.id, !b.isActive, moderatorName);
                refreshAdminData();
            });
            binsContainer.addView(card);
        }

        // 4. Coin value configuration (FR-10.3)
        coinsContainer.removeAllViews();
        for (WasteCategory wc : repo.getWasteCategories()) {
            View card = LayoutInflater.from(this).inflate(R.layout.item_transaction_row, coinsContainer, false);
            ((TextView) card.findViewById(R.id.tv_tx_title)).setText(wc.displayName + " Deposit");
            ((TextView) card.findViewById(R.id.tv_tx_meta)).setText("Allowed range: " + wc.minCoinValue + "–" + wc.maxCoinValue + " Coins (Tap to edit)");
            TextView val = card.findViewById(R.id.tv_tx_amount);
            val.setText(wc.coinValue + " Coins");
            val.setTextColor(ContextCompat.getColor(this, R.color.civicx_secondary));
            card.setOnClickListener(v -> showEditCoinDialog(wc));
            coinsContainer.addView(card);
        }

        // 5. User moderation (FR-10.2)
        usersContainer.removeAllViews();
        for (User u : repo.getCitizenUsers()) {
            View card = LayoutInflater.from(this).inflate(R.layout.item_transaction_row, usersContainer, false);
            ((TextView) card.findViewById(R.id.tv_tx_title)).setText(u.fullName + " (" + u.civicId + ")");
            ((TextView) card.findViewById(R.id.tv_tx_meta)).setText(u.tier + " • " + u.walletBalance + " Coins • Tap to moderate");
            TextView st = card.findViewById(R.id.tv_tx_amount);
            st.setText(u.status);
            st.setTextColor(ContextCompat.getColor(this,
                    "ACTIVE".equals(u.status) ? R.color.civicx_success : R.color.civicx_error));
            card.setOnClickListener(v -> showModerateUserDialog(u));
            usersContainer.addView(card);
        }

        // 6. Audit Log (FR-10.8)
        auditContainer.removeAllViews();
        for (AuditLogEntry a : repo.getAuditLogs()) {
            View card = LayoutInflater.from(this).inflate(R.layout.item_transaction_row, auditContainer, false);
            ((TextView) card.findViewById(R.id.tv_tx_title)).setText(a.targetSummary);
            ((TextView) card.findViewById(R.id.tv_tx_meta)).setText(a.actorName + " • " + CivicXRepository.formatRelativeTime(a.createdAt));
            TextView type = card.findViewById(R.id.tv_tx_amount);
            type.setText(a.actionType);
            type.setTextColor(ContextCompat.getColor(this, R.color.civicx_primary));
            auditContainer.addView(card);
        }

        switchTab(activeTab);
    }

    private void showAddBinDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (16 * getResources().getDisplayMetrics().density);
        layout.setPadding(p, p, p, 0);

        EditText etCode = new EditText(this);
        etCode.setHint("Bin Code (e.g. BIN-OAK-022)");
        EditText etName = new EditText(this);
        etName.setHint("Bin Name (e.g. Greenway North Bin #22)");
        EditText etCats = new EditText(this);
        etCats.setHint("Categories (e.g. Plastic, Metal, Glass)");
        etCats.setText("Plastic, Metal, Glass");

        layout.addView(etCode);
        layout.addView(etName);
        layout.addView(etCats);

        new AlertDialog.Builder(this)
                .setTitle("Provision New CivicBin")
                .setView(layout)
                .setPositiveButton("Create", (d, w) -> {
                    String code = etCode.getText().toString().trim();
                    String name = etName.getText().toString().trim();
                    String cats = etCats.getText().toString().trim();
                    if (code.isEmpty() || name.isEmpty()) return;
                    repo.createCivicBin(code, name, cats, "QR & NFC",
                            CivicXRepository.DEFAULT_USER_LAT + 0.0005,
                            CivicXRepository.DEFAULT_USER_LNG + 0.0006,
                            "Oak Park District", moderatorName);
                    refreshAdminData();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showEditCoinDialog(WasteCategory wc) {
        EditText input = new EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(wc.coinValue));
        new AlertDialog.Builder(this)
                .setTitle("Configure " + wc.displayName + " Coins (" + wc.minCoinValue + "–" + wc.maxCoinValue + ")")
                .setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    try {
                        int val = Integer.parseInt(input.getText().toString().trim());
                        if (!repo.updateCategoryCoinValue(wc.categoryKey, val, moderatorName)) {
                            Toast.makeText(this, "Value outside allowed range.", Toast.LENGTH_SHORT).show();
                        } else {
                            refreshAdminData();
                        }
                    } catch (NumberFormatException ignored) {
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showModerateUserDialog(User u) {
        String[] opts = new String[]{"ACTIVE", "SUSPENDED", "BANNED"};
        new AlertDialog.Builder(this)
                .setTitle("Moderate " + u.fullName + " (" + u.civicId + ")")
                .setItems(opts, (d, which) -> {
                    repo.updateUserAccountStatus(u.id, opts[which], moderatorName);
                    refreshAdminData();
                })
                .show();
    }

    private TextView makeEmptyNote(String msg) {
        TextView tv = new TextView(this);
        tv.setText(msg);
        tv.setPadding(16, 20, 16, 20);
        tv.setTextAppearance(R.style.TextAppearance_CivicX_BodyMd);
        tv.setTextColor(ContextCompat.getColor(this, R.color.civicx_on_surface_variant));
        return tv;
    }
}
