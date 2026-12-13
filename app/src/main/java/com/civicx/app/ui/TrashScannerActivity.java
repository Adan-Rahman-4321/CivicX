package com.civicx.app.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.model.User;
import com.civicx.app.model.WasteCategory;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class TrashScannerActivity extends AppCompatActivity {

    private CivicXRepository repo;
    private GridLayout gridCategories;
    private TextView tvPhotoStatus, tvEstReward, tvGuidanceText;
    private ImageView ivScanPreview;

    private final List<WasteCategory> categories = new ArrayList<>();
    private final List<View> categoryCards = new ArrayList<>();
    private WasteCategory selectedCategory;
    private String capturedPhotoUri = "sample://pet_bottle_capture";
    private Uri pendingCameraUri;

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && pendingCameraUri != null) {
                    capturedPhotoUri = pendingCameraUri.toString();
                    ivScanPreview.setImageURI(pendingCameraUri);
                    tvPhotoStatus.setText("Photo captured");
                }
            });

    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    capturedPhotoUri = uri.toString();
                    ivScanPreview.setImageURI(uri);
                    tvPhotoStatus.setText("Photo uploaded");
                }
            });

    private final ActivityResultLauncher<String> cameraPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    launchCameraCapture();
                } else {
                    Toast.makeText(this, "Camera permission denied — using sample capture.", Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trash_scanner);

        repo = new CivicXRepository(this);
        gridCategories = findViewById(R.id.grid_categories);
        tvPhotoStatus = findViewById(R.id.tv_photo_status);
        tvEstReward = findViewById(R.id.tv_est_reward);
        tvGuidanceText = findViewById(R.id.tv_guidance_text);
        ivScanPreview = findViewById(R.id.iv_scan_preview);

        // Render clean placeholder preview bitmap
        ivScanPreview.setImageBitmap(createWastePreviewPlaceholder());

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_take_photo).setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                launchCameraCapture();
            } else {
                cameraPermLauncher.launch(Manifest.permission.CAMERA);
            }
        });
        findViewById(R.id.btn_upload_photo).setOnClickListener(v -> pickImageLauncher.launch("image/*"));

        populateCategories();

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

    private void launchCameraCapture() {
        try {
            File dir = new File(getFilesDir(), "photos");
            if (!dir.exists()) dir.mkdirs();
            File photo = new File(dir, "scan_" + System.currentTimeMillis() + ".jpg");
            pendingCameraUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photo);
            takePictureLauncher.launch(pendingCameraUri);
        } catch (Exception e) {
            Toast.makeText(this, "Camera unavailable on emulator; sample photo attached.", Toast.LENGTH_SHORT).show();
            tvPhotoStatus.setText("Photo captured");
        }
    }

    private void populateCategories() {
        categories.clear();
        categories.addAll(repo.getWasteCategories());
        gridCategories.removeAllViews();
        categoryCards.clear();

        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int cellWidth = (screenWidth - (int) (56 * getResources().getDisplayMetrics().density)) / 3;

        for (int i = 0; i < categories.size(); i++) {
            WasteCategory wc = categories.get(i);
            View card = LayoutInflater.from(this).inflate(R.layout.item_waste_category, gridCategories, false);
            ImageView icon = card.findViewById(R.id.iv_cat_icon);
            TextView name = card.findViewById(R.id.tv_cat_name);
            TextView coins = card.findViewById(R.id.tv_cat_coins);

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

        if (!categories.isEmpty()) {
            selectCategory(categories.get(0));
        }
    }

    private void selectCategory(WasteCategory wc) {
        selectedCategory = wc;
        tvEstReward.setText("+" + wc.coinValue + " CivicCoins");
        tvGuidanceText.setText(wc.binGuidance);

        for (int i = 0; i < categories.size(); i++) {
            boolean active = categories.get(i).categoryKey.equals(wc.categoryKey);
            View card = categoryCards.get(i);
            card.setBackgroundResource(active ? R.drawable.bg_category_selected : R.drawable.bg_input_box);
            ImageView icon = card.findViewById(R.id.iv_cat_icon);
            icon.setColorFilter(ContextCompat.getColor(this,
                    active ? R.color.civicx_primary : R.color.civicx_on_surface_variant));
        }
    }

    private int getIconForCategory(String key) {
        if ("plastic".equals(key)) return R.drawable.ic_bottle;
        if ("metal".equals(key)) return R.drawable.ic_can;
        if ("paper".equals(key)) return R.drawable.ic_paper;
        if ("glass".equals(key)) return R.drawable.ic_glass;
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
