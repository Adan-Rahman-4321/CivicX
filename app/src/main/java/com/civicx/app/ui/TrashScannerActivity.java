package com.civicx.app.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.backend.WasteClassifierAI;
import com.civicx.app.model.User;
import com.civicx.app.model.WasteCategory;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Trash Scanner screen.
 *
 * FRD Requirements satisfied here
 * ────────────────────────────────
 * FR-2.1  Camera capture and gallery upload.
 * FR-2.2  AI classification via {@link WasteClassifierAI} (ML Kit on-device).
 *         After a photo is taken/picked the AI runs automatically.
 * FR-2.3  Disposal guidance shown after classification.
 * FR-2.4  Estimated CivicCoin reward shown before proceeding to deposit.
 * FR-2.5  Scan event logged via repo.logTrashScan() on proceeding.
 * FR-2.6  Manual category grid always visible — user can override AI result.
 */
public class TrashScannerActivity extends AppCompatActivity {

    private CivicXRepository repo;
    private GridLayout gridCategories;
    private TextView tvPhotoStatus, tvEstReward, tvGuidanceText;
    private ImageView ivScanPreview;

    // AI result panel
    private LinearLayout layoutAiResult;
    private TextView tvAiLabel, tvAiConfidence, tvAiStatus;
    private ProgressBar pbAiLoading;

    private final List<WasteCategory> categories = new ArrayList<>();
    private final List<View>          categoryCards = new ArrayList<>();
    private WasteCategory selectedCategory;
    private String capturedPhotoUri = "sample://civic_capture";
    private Uri    pendingCameraUri;

    // ── Activity Result launchers ─────────────────────────────────────────────

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && pendingCameraUri != null) {
                    capturedPhotoUri = pendingCameraUri.toString();
                    ivScanPreview.setImageURI(pendingCameraUri);
                    tvPhotoStatus.setText("Photo captured — analysing…");
                    runAiClassificationFromUri(pendingCameraUri);
                }
            });

    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    capturedPhotoUri = uri.toString();
                    ivScanPreview.setImageURI(uri);
                    tvPhotoStatus.setText("Photo uploaded — analysing…");
                    runAiClassificationFromUri(uri);
                }
            });

    private final ActivityResultLauncher<String> cameraPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) launchCameraCapture();
                else Toast.makeText(this, "Camera permission denied — using sample capture.", Toast.LENGTH_SHORT).show();
            });

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trash_scanner);

        repo           = new CivicXRepository(this);
        gridCategories = findViewById(R.id.grid_categories);
        tvPhotoStatus  = findViewById(R.id.tv_photo_status);
        tvEstReward    = findViewById(R.id.tv_est_reward);
        tvGuidanceText = findViewById(R.id.tv_guidance_text);
        ivScanPreview  = findViewById(R.id.iv_scan_preview);

        // AI result panel (optional views — may not exist in older layout versions)
        layoutAiResult  = findViewById(R.id.layout_ai_result);
        tvAiLabel       = findViewById(R.id.tv_ai_label);
        tvAiConfidence  = findViewById(R.id.tv_ai_confidence);
        tvAiStatus      = findViewById(R.id.tv_ai_status);
        pbAiLoading     = findViewById(R.id.pb_ai_loading);

        ivScanPreview.setImageBitmap(createWastePreviewPlaceholder());
        setAiPanelVisible(false);

        // Back
        View btnBack = findViewById(R.id.btn_back);
        if (btnBack != null) btnBack.setOnClickListener(v -> finish());

        // Camera / gallery
        findViewById(R.id.btn_take_photo).setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                launchCameraCapture();
            } else {
                cameraPermLauncher.launch(Manifest.permission.CAMERA);
            }
        });
        findViewById(R.id.btn_upload_photo).setOnClickListener(v ->
                pickImageLauncher.launch("image/*"));

        populateCategories();

        // Proceed to bin verification
        findViewById(R.id.btn_proceed_verify).setOnClickListener(v -> {
            User user = repo.getCurrentUser();
            if (user == null || selectedCategory == null) {
                Toast.makeText(this, "Select a waste category first.", Toast.LENGTH_SHORT).show();
                return;
            }
            long scanId = repo.logTrashScan(
                    user.id,
                    capturedPhotoUri,
                    selectedCategory.categoryKey,
                    selectedCategory.coinValue,
                    selectedCategory.binGuidance);

            Intent intent = new Intent(this, BinVerificationActivity.class);
            intent.putExtra("scan_id", scanId);
            intent.putExtra("category_key", selectedCategory.categoryKey);
            startActivity(intent);
        });
    }

    // ── AI Classification (FR-2.2) ────────────────────────────────────────────

    /**
     * Runs ML Kit classification on a URI image (camera or gallery).
     * Shows a loading indicator while the model processes (async).
     */
    private void runAiClassificationFromUri(Uri uri) {
        setAiLoading(true);
        WasteClassifierAI.getInstance().classifyFromUri(this, uri, result -> {
            setAiLoading(false);
            handleClassificationResult(result);
        });
    }

    /**
     * Handles the AI result:
     *  - CONFIDENT → auto-selects the category, shows guidance + reward preview
     *  - UNCERTAIN  → shows "AI unsure" message, keeps manual selector active (FR-2.6)
     *  - FAILED     → shows error, manual selector stays active
     */
    private void handleClassificationResult(WasteClassifierAI.ClassificationResult result) {
        switch (result.status) {
            case CONFIDENT:
                // FR-2.2: auto-select the detected category
                autoSelectCategory(result.categoryKey);
                showAiPanel(
                        "🤖 AI detected: " + result.detectedItem,
                        Math.round(result.confidence * 100) + "% confident",
                        "✓ Category auto-selected — tap to change");
                tvPhotoStatus.setText("Photo analysed by AI ✓");
                break;

            case UNCERTAIN:
                // FR-2.6: AI unsure — keep manual selector, show hint
                showAiPanel(
                        "🤖 AI: possibly " + result.detectedItem,
                        Math.round(result.confidence * 100) + "% (below threshold)",
                        "⚠ Please select category manually");
                tvPhotoStatus.setText("AI result uncertain — select manually");
                break;

            case FAILED:
                showAiPanel("🤖 AI unavailable", "—", "Select category manually");
                tvPhotoStatus.setText("Select waste category below");
                break;
        }
    }

    // ── Category grid ─────────────────────────────────────────────────────────

    private void populateCategories() {
        categories.clear();
        categories.addAll(repo.getWasteCategories());
        gridCategories.removeAllViews();
        categoryCards.clear();

        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int cellWidth   = (screenWidth - (int)(56 * getResources().getDisplayMetrics().density)) / 3;

        for (int i = 0; i < categories.size(); i++) {
            WasteCategory wc   = categories.get(i);
            View card = LayoutInflater.from(this)
                    .inflate(R.layout.item_waste_category, gridCategories, false);

            ImageView icon  = card.findViewById(R.id.iv_cat_icon);
            TextView  name  = card.findViewById(R.id.tv_cat_name);
            TextView  coins = card.findViewById(R.id.tv_cat_coins);

            name.setText(wc.displayName);
            coins.setText("+" + wc.coinValue);
            icon.setImageResource(getIconForCategory(wc.categoryKey));

            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = cellWidth;
            lp.setMargins(4, 4, 4, 4);
            card.setLayoutParams(lp);
            card.setOnClickListener(v -> selectCategory(wc));

            gridCategories.addView(card);
            categoryCards.add(card);
        }

        if (!categories.isEmpty()) selectCategory(categories.get(0));
    }

    /** Selects a category by key — called by both user tap and AI result. */
    private void autoSelectCategory(String categoryKey) {
        for (WasteCategory wc : categories) {
            if (wc.categoryKey.equals(categoryKey)) {
                selectCategory(wc);
                return;
            }
        }
    }

    private void selectCategory(WasteCategory wc) {
        selectedCategory = wc;
        // FR-2.4 — estimated reward
        tvEstReward.setText("+" + wc.coinValue + " CivicCoins");
        // FR-2.3 — disposal guidance
        tvGuidanceText.setText(wc.binGuidance);

        for (int i = 0; i < categories.size(); i++) {
            boolean active = categories.get(i).categoryKey.equals(wc.categoryKey);
            View card      = categoryCards.get(i);
            card.setBackgroundResource(active ? R.drawable.bg_category_selected : R.drawable.bg_input_box);
            ImageView icon = card.findViewById(R.id.iv_cat_icon);
            icon.setColorFilter(ContextCompat.getColor(this,
                    active ? R.color.civicx_primary : R.color.civicx_on_surface_variant));
        }
    }

    // ── UI helpers ────────────────────────────────────────────────────────────

    private void showAiPanel(String label, String confidence, String status) {
        if (layoutAiResult == null) return;
        setAiPanelVisible(true);
        if (tvAiLabel      != null) tvAiLabel.setText(label);
        if (tvAiConfidence != null) tvAiConfidence.setText(confidence);
        if (tvAiStatus     != null) tvAiStatus.setText(status);
    }

    private void setAiLoading(boolean loading) {
        if (pbAiLoading    != null) pbAiLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (layoutAiResult != null && loading) layoutAiResult.setVisibility(View.GONE);
    }

    private void setAiPanelVisible(boolean visible) {
        if (layoutAiResult != null)
            layoutAiResult.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void launchCameraCapture() {
        try {
            File dir   = new File(getFilesDir(), "photos");
            if (!dir.exists()) dir.mkdirs();
            File photo = new File(dir, "scan_" + System.currentTimeMillis() + ".jpg");
            pendingCameraUri = FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", photo);
            takePictureLauncher.launch(pendingCameraUri);
        } catch (Exception e) {
            Toast.makeText(this, "Camera unavailable — sample photo attached.", Toast.LENGTH_SHORT).show();
            tvPhotoStatus.setText("Photo captured");
        }
    }

    private int getIconForCategory(String key) {
        if ("plastic".equals(key)) return R.drawable.ic_bottle;
        if ("metal".equals(key))   return R.drawable.ic_can;
        if ("paper".equals(key))   return R.drawable.ic_paper;
        if ("glass".equals(key))   return R.drawable.ic_glass;
        return R.drawable.ic_bin;
    }

    private Bitmap createWastePreviewPlaceholder() {
        Bitmap bmp = Bitmap.createBitmap(400, 220, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(bmp);
        c.drawColor(android.graphics.Color.parseColor("#2D4A3E"));
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setColor(android.graphics.Color.parseColor("#3E6254"));
        c.drawCircle(200, 110, 70, p);
        return bmp;
    }
}
