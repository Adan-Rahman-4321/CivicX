package com.civicx.app.ui;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.backend.QrCodeGenerator;
import com.civicx.app.model.CleanupEvent;
import com.civicx.app.model.User;
import com.civicx.app.model.VerificationOutcome;

import java.util.List;

public class EventChallengeVerificationActivity extends AppCompatActivity {

    private CivicXRepository repo;
    private TextView etabEvent, etabPhoto, tvPlantingPhotoLabel, tvSubmitMissionStatus;
    private LinearLayout epanelEvent, epanelPhoto, verifySubmitMsg;
    private EditText etMissionNotes;
    private boolean isEventMode = true;
    private long challengeId = 2L;
    private String photoUri = "sample://tree_planting_proof";
    private CleanupEvent cleanupEvent;

    private final ActivityResultLauncher<String> pickPhotoLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    photoUri = uri.toString();
                    tvPlantingPhotoLabel.setText("Planting photo attached");
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_event_challenge_verification);

        repo = new CivicXRepository(this);
        etabEvent = findViewById(R.id.etab_event);
        etabPhoto = findViewById(R.id.etab_photo);
        epanelEvent = findViewById(R.id.epanel_event);
        epanelPhoto = findViewById(R.id.epanel_photo);
        verifySubmitMsg = findViewById(R.id.verify_submit_msg);
        tvSubmitMissionStatus = findViewById(R.id.tv_submit_mission_status);
        tvPlantingPhotoLabel = findViewById(R.id.tv_planting_photo_label);
        etMissionNotes = findViewById(R.id.et_mission_notes);

        challengeId = getIntent().getLongExtra("challenge_id", 2L);
        String mode = getIntent().getStringExtra("mode");

        List<CleanupEvent> events = repo.getCleanupEvents();
        if (!events.isEmpty()) {
            cleanupEvent = events.get(0);
            ((TextView) findViewById(R.id.tv_event_title)).setText(cleanupEvent.title);
            ((TextView) findViewById(R.id.tv_event_schedule)).setText(cleanupEvent.scheduleLabel + " • " + cleanupEvent.locationName);
            ((TextView) findViewById(R.id.tv_event_host)).setText("Host: " + cleanupEvent.hostName);
            ((TextView) findViewById(R.id.tv_event_reward)).setText("+" + cleanupEvent.rewardCoins);
            ((TextView) findViewById(R.id.tv_event_code)).setText(cleanupEvent.eventCode);

            ImageView qr = findViewById(R.id.iv_event_qr);
            qr.setImageBitmap(QrCodeGenerator.generateQrBitmap(
                    cleanupEvent.eventCode, 220,
                    ContextCompat.getColor(this, R.color.civicx_primary), Color.TRANSPARENT));
        }

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        etabEvent.setOnClickListener(v -> switchMode(true));
        etabPhoto.setOnClickListener(v -> switchMode(false));
        findViewById(R.id.btn_upload_planting_photo).setOnClickListener(v -> pickPhotoLauncher.launch("image/*"));

        findViewById(R.id.btn_submit_mission).setOnClickListener(v -> {
            User user = repo.getCurrentUser();
            if (user == null) return;
            String eventType = isEventMode ? "CLEANUP_EVENT" : "GREEN_CHALLENGE_PHOTO";
            int rewardCoins = isEventMode ? (cleanupEvent != null ? cleanupEvent.rewardCoins : 100) : 300;
            String notes = isEventMode
                    ? "Cleanup check-in: " + (cleanupEvent != null ? cleanupEvent.eventCode : "EVT-RIV-209")
                    : etMissionNotes.getText().toString().trim();
            if (notes.isEmpty()) notes = "Planted 1 native oak sapling near Oak Park north path.";

            VerificationOutcome out = repo.submitMissionOrPhotoVerification(
                    user.id, isEventMode ? 0L : challengeId, eventType,
                    CivicXRepository.DEFAULT_USER_LAT, CivicXRepository.DEFAULT_USER_LNG,
                    isEventMode ? null : photoUri, notes, rewardCoins);

            verifySubmitMsg.setVisibility(View.VISIBLE);
            tvSubmitMissionStatus.setText(out.message);
            Toast.makeText(this, "Submitted (" + out.eventCode + ")!", Toast.LENGTH_SHORT).show();
        });

        switchMode(!"photo".equals(mode));
    }

    private void switchMode(boolean eventMode) {
        isEventMode = eventMode;
        etabEvent.setBackgroundResource(eventMode ? R.drawable.bg_segmented_active : 0);
        etabEvent.setTextColor(ContextCompat.getColor(this,
                eventMode ? R.color.civicx_on_surface : R.color.civicx_on_surface_variant));
        etabPhoto.setBackgroundResource(!eventMode ? R.drawable.bg_segmented_active : 0);
        etabPhoto.setTextColor(ContextCompat.getColor(this,
                !eventMode ? R.color.civicx_on_surface : R.color.civicx_on_surface_variant));
        epanelEvent.setVisibility(eventMode ? View.VISIBLE : View.GONE);
        epanelPhoto.setVisibility(eventMode ? View.GONE : View.VISIBLE);
    }
}
