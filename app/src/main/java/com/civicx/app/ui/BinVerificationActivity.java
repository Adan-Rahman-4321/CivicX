package com.civicx.app.ui;

import android.app.PendingIntent;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.nfc.NfcAdapter;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.backend.FraudDetectionAI;
import com.civicx.app.backend.GeoUtils;
import com.civicx.app.backend.QrCodeGenerator;
import com.civicx.app.model.CivicBin;
import com.civicx.app.model.User;
import com.civicx.app.model.VerificationOutcome;
import com.civicx.app.model.WasteCategory;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

public class BinVerificationActivity extends AppCompatActivity {

    private CivicXRepository repo;
    private long scanId = -1L;
    private String categoryKey = "plastic";
    private int categoryCoins = 15;

    private List<CivicBin> bins = new ArrayList<>();
    private CivicBin selectedBin;
    private int gpsModeIndex = 0; // 0: Within 15m (4m), 1: Outside 15m (42m), 2: GPS Drift >75m (Flagged)

    private ImageView ivBinQr, ivCheckGps, ivCheckCooldown;
    private TextView tvBinCode, tvBinName, tvBinSubtitle, tvGpsDetail, badgeGps;
    private TextView tvCooldownDetail, badgeCooldown, tvCapDetail, tvCapLeft, tvVerifySuccessMsg;
    private LinearLayout verifySuccessBanner;
    private MaterialButton btnConfirmDeposit;
    private Spinner spinnerBins, spinnerGpsMode;

    private NfcAdapter nfcAdapter;
    private PendingIntent nfcPendingIntent;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_bin_verification);

        repo = new CivicXRepository(this);
        scanId = getIntent().getLongExtra("scan_id", -1L);
        String passedCat = getIntent().getStringExtra("category_key");
        if (passedCat != null && !passedCat.isEmpty()) categoryKey = passedCat;

        for (WasteCategory wc : repo.getWasteCategories()) {
            if (wc.categoryKey.equals(categoryKey)) {
                categoryCoins = wc.coinValue;
                break;
            }
        }

        ivBinQr = findViewById(R.id.iv_bin_qr);
        tvBinCode = findViewById(R.id.tv_bin_code);
        tvBinName = findViewById(R.id.tv_bin_name);
        tvBinSubtitle = findViewById(R.id.tv_bin_subtitle);
        ivCheckGps = findViewById(R.id.iv_check_gps);
        tvGpsDetail = findViewById(R.id.tv_gps_detail);
        badgeGps = findViewById(R.id.badge_gps);
        ivCheckCooldown = findViewById(R.id.iv_check_cooldown);
        tvCooldownDetail = findViewById(R.id.tv_cooldown_detail);
        badgeCooldown = findViewById(R.id.badge_cooldown);
        tvCapDetail = findViewById(R.id.tv_cap_detail);
        tvCapLeft = findViewById(R.id.tv_cap_left);
        verifySuccessBanner = findViewById(R.id.verify_success_banner);
        tvVerifySuccessMsg = findViewById(R.id.tv_verify_success_msg);
        btnConfirmDeposit = findViewById(R.id.btn_confirm_deposit);
        spinnerBins = findViewById(R.id.spinner_bins);
        spinnerGpsMode = findViewById(R.id.spinner_gps_mode);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_view_states).setOnClickListener(v -> {
            Intent i = new Intent(this, VerificationStatesActivity.class);
            i.putExtra("initial_state", scanId <= 0 ? "empty" : "error");
            startActivity(i);
        });
        findViewById(R.id.btn_view_wallet).setOnClickListener(v -> {
            Intent i = new Intent(this, MainActivity.class);
            i.putExtra("tab_id", R.id.nav_wallet);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
            finish();
        });
        findViewById(R.id.btn_scan_qr_camera).setOnClickListener(v -> showManualQrDialog());

        setupSpinners();
        setupNfc();

        btnConfirmDeposit.setOnClickListener(v -> executeVerification("BIN_QR"));
    }

    private void setupSpinners() {
        bins = repo.getActiveBins();
        List<String> binNames = new ArrayList<>();
        for (CivicBin b : bins) {
            binNames.add(b.name + " (" + b.binCode + ")");
        }
        ArrayAdapter<String> binAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, binNames);
        binAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerBins.setAdapter(binAdapter);

        String preselectedCode = getIntent().getStringExtra("bin_code");
        if (preselectedCode != null) {
            for (int i = 0; i < bins.size(); i++) {
                if (bins.get(i).binCode.equalsIgnoreCase(preselectedCode)) {
                    spinnerBins.setSelection(i);
                    break;
                }
            }
        }

        spinnerBins.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < bins.size()) {
                    selectedBin = bins.get(position);
                    refreshVerificationChecks();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        String[] gpsModes = new String[]{"On-Site (4 m)", "Too Far (42 m)", "GPS Drift (140 m)"};
        ArrayAdapter<String> gpsAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, gpsModes);
        gpsAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerGpsMode.setAdapter(gpsAdapter);
        spinnerGpsMode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                gpsModeIndex = position;
                refreshVerificationChecks();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        if (!bins.isEmpty()) {
            selectedBin = bins.get(0);
            refreshVerificationChecks();
        }
    }

    private double[] getEffectiveUserLatLng() {
        if (selectedBin == null) {
            return new double[]{CivicXRepository.DEFAULT_USER_LAT, CivicXRepository.DEFAULT_USER_LNG};
        }
        if (gpsModeIndex == 1) {
            // ~42m offset
            return new double[]{selectedBin.latitude + 0.00038, selectedBin.longitude};
        } else if (gpsModeIndex == 2) {
            // ~140m offset -> flagged for review
            return new double[]{selectedBin.latitude + 0.00126, selectedBin.longitude};
        }
        // ~4.2m on-site
        return new double[]{selectedBin.latitude + 0.000038, selectedBin.longitude};
    }

    private void refreshVerificationChecks() {
        if (selectedBin == null) return;
        User user = repo.getCurrentUser();
        if (user == null) return;

        tvBinCode.setText(selectedBin.binCode);
        tvBinName.setText(selectedBin.name);
        tvBinSubtitle.setText("Scan bin QR code or tap NFC tag to verify " + categoryKey + " deposit.");
        ivBinQr.setImageBitmap(QrCodeGenerator.generateQrBitmap(
                selectedBin.binCode, 220,
                ContextCompat.getColor(this, R.color.civicx_primary), Color.TRANSPARENT));

        btnConfirmDeposit.setText("Confirm QR / NFC Deposit (+" + categoryCoins + " Coins)");

        double[] latLng = getEffectiveUserLatLng();
        double dist = GeoUtils.haversineMeters(latLng[0], latLng[1], selectedBin.latitude, selectedBin.longitude);
        int radius = repo.getConfigInt("proximity_radius_m", 15);
        if (dist <= radius) {
            tvGpsDetail.setText("Within " + radius + " m radius (" + String.format(java.util.Locale.US, "%.1f m", dist) + ")");
            badgeGps.setText("Passed");
            badgeGps.setBackgroundResource(R.drawable.bg_badge_success);
            badgeGps.setTextColor(ContextCompat.getColor(this, R.color.civicx_on_success_container));
            ivCheckGps.setColorFilter(ContextCompat.getColor(this, R.color.civicx_success));
        } else {
            tvGpsDetail.setText("Outside " + radius + " m radius (" + Math.round(dist) + " m)");
            badgeGps.setText(dist > radius * 5 ? "Flagged" : "Too Far");
            badgeGps.setBackgroundResource(R.drawable.bg_badge_error);
            badgeGps.setTextColor(ContextCompat.getColor(this, R.color.civicx_on_error_container));
            ivCheckGps.setColorFilter(ContextCompat.getColor(this, R.color.civicx_error));
        }

        int cooldownMin = repo.getConfigInt("cooldown_minutes", 15);
        long secSince = repo.getSecondsSinceLastBinSubmission(user.id, selectedBin.id);
        if (secSince >= cooldownMin * 60L) {
            tvCooldownDetail.setText("No repeat submission in " + cooldownMin + "m");
            badgeCooldown.setText("Ready");
            badgeCooldown.setBackgroundResource(R.drawable.bg_badge_success);
            badgeCooldown.setTextColor(ContextCompat.getColor(this, R.color.civicx_on_success_container));
            ivCheckCooldown.setColorFilter(ContextCompat.getColor(this, R.color.civicx_success));
        } else {
            long rem = Math.max(1, (cooldownMin * 60L - secSince + 59) / 60);
            tvCooldownDetail.setText(rem + "m remaining on this bin");
            badgeCooldown.setText("Cooldown");
            badgeCooldown.setBackgroundResource(R.drawable.bg_badge_warning);
            badgeCooldown.setTextColor(ContextCompat.getColor(this, R.color.civicx_on_warning_container));
            ivCheckCooldown.setColorFilter(ContextCompat.getColor(this, R.color.civicx_warning));
        }

        int usedToday = repo.getActionsUsedToday(user.id);
        int cap = repo.getConfigInt("daily_action_cap", 10);
        tvCapDetail.setText(usedToday + " of " + cap + " actions used today");
        tvCapLeft.setText(Math.max(0, cap - usedToday) + " left");
    }

    private void executeVerification(String eventType) {
        User user = repo.getCurrentUser();
        if (user == null || selectedBin == null) return;

        double[] latLng = getEffectiveUserLatLng();

        // ── FR-4.8: AI-enhanced fraud pre-screen ─────────────────────────────
        FraudDetectionAI.FraudInput fraudInput = new FraudDetectionAI.FraudInput();
        fraudInput.eventsLastHour          = repo.getActionsInLastHour(user.id);
        fraudInput.distinctBinsLast15Min   = repo.getDistinctBinsLast15Min(user.id);
        fraudInput.lifetimeVerifiedActions = user.verifiedActionsCount;
        fraudInput.pendingCoinAward        = categoryCoins;
        fraudInput.localHourOfDay          = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        fraudInput.isEmulator              = false; // FraudDetectionAI checks Build.MODEL internally

        FraudDetectionAI.FraudResult fraud =
                FraudDetectionAI.getInstance().evaluate(fraudInput);

        // Hard block — FR-4.8: route to admin review without auto-approving
        if (fraud.decision == FraudDetectionAI.Decision.REJECT) {
            Intent i = new Intent(this, VerificationStatesActivity.class);
            i.putExtra("initial_state", "flagged");
            i.putExtra("detail_msg", "Verification blocked: " + fraud.reason);
            startActivity(i);
            return;
        }

        // FLAG decision: still attempt verification but pass fraud score so
        // VerificationRewardEngine can route to admin queue
        boolean locationSpoofSuspected = fraud.decision == FraudDetectionAI.Decision.FLAG;

        VerificationOutcome outcome = repo.verifyBinDeposit(
                user.id, scanId, selectedBin.binCode, categoryKey,
                eventType, latLng[0], latLng[1], locationSpoofSuspected);

        refreshVerificationChecks();

        if (outcome.status == VerificationOutcome.Status.APPROVED) {
            verifySuccessBanner.setVisibility(View.VISIBLE);
            String msg = outcome.message;
            if (outcome.tierUpgraded) {
                msg += " Tier upgraded to " + outcome.newTier + "!";
            }
            tvVerifySuccessMsg.setText(msg);
            Toast.makeText(this, "+" + outcome.coinsCredited + " CivicCoins credited!", Toast.LENGTH_SHORT).show();
        } else if (outcome.status == VerificationOutcome.Status.FLAGGED_FOR_REVIEW) {
            Intent i = new Intent(this, VerificationStatesActivity.class);
            i.putExtra("initial_state", "flagged");
            i.putExtra("event_code", outcome.eventCode);
            i.putExtra("detail_msg", outcome.message);
            startActivity(i);
        } else {
            Intent i = new Intent(this, VerificationStatesActivity.class);
            i.putExtra("initial_state", "error");
            i.putExtra("error_title", outcome.status == VerificationOutcome.Status.REJECTED_COOLDOWN
                    ? "Cooldown active"
                    : outcome.status == VerificationOutcome.Status.REJECTED_DAILY_CAP
                    ? "Daily reward cap reached"
                    : "Outside bin proximity");
            i.putExtra("detail_msg", outcome.message);
            startActivity(i);
        }
    }

    private void showManualQrDialog() {
        EditText input = new EditText(this);
        input.setHint("e.g. BIN-OAK-014 or BIN-TRN-003");
        input.setText(selectedBin != null ? selectedBin.binCode : "BIN-OAK-014");
        new AlertDialog.Builder(this)
                .setTitle("Scan / Enter CivicBin QR Code")
                .setView(input)
                .setPositiveButton("Match Bin", (d, w) -> {
                    String code = input.getText().toString().trim();
                    CivicBin found = repo.getBinByCodeOrNfc(code);
                    if (found == null) {
                        Toast.makeText(this, "No active CivicBin found for " + code, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    for (int i = 0; i < bins.size(); i++) {
                        if (bins.get(i).id == found.id) {
                            spinnerBins.setSelection(i);
                            break;
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void setupNfc() {
        nfcAdapter = NfcAdapter.getDefaultAdapter(this);
        if (nfcAdapter != null) {
            Intent intent = new Intent(this, getClass()).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            nfcPendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_MUTABLE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (nfcAdapter != null && nfcPendingIntent != null) {
            try {
                nfcAdapter.enableForegroundDispatch(this, nfcPendingIntent,
                        new IntentFilter[]{new IntentFilter(NfcAdapter.ACTION_TAG_DISCOVERED)}, null);
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (nfcAdapter != null) {
            try {
                nfcAdapter.disableForegroundDispatch(this);
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (NfcAdapter.ACTION_TAG_DISCOVERED.equals(intent.getAction())) {
            Toast.makeText(this, "NFC Tag detected! Verifying deposit...", Toast.LENGTH_SHORT).show();
            executeVerification("BIN_NFC");
        }
    }
}
