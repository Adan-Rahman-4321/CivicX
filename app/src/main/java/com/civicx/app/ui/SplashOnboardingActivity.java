package com.civicx.app.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.backend.FirebaseAuthManager;
import com.civicx.app.backend.JwtSessionManager;
import com.civicx.app.model.User;
import com.google.android.material.button.MaterialButton;

public class SplashOnboardingActivity extends AppCompatActivity {

    private int step = 1;
    private View dot1, dot2, dot3;
    private FrameLayout iconContainer;
    private ImageView ivIcon;
    private TextView tvTag, tvTitle, tvDesc;
    private MaterialButton btnContinue;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        CivicXRepository repo = new CivicXRepository(this);
        JwtSessionManager session = repo.getSessionManager();

        // 1. Check Firebase Auth session first (most authoritative)
        FirebaseAuthManager firebaseAuthManager = FirebaseAuthManager.getInstance(this);
        if (firebaseAuthManager.isSignedIn()) {
            com.google.firebase.auth.FirebaseUser fbUser = firebaseAuthManager.getCurrentUser();
            User user = repo.createOrSyncFirebaseUser(
                    fbUser.getUid(), fbUser.getEmail(), fbUser.getDisplayName());
            if (user != null) {
                routeAuthenticatedUser(user);
                return;
            }
        }

        // 2. Fall back to local JWT session (demo / offline users)
        if (session.hasValidSession()) {
            User user = repo.getCurrentUser();
            if (user != null) {
                routeAuthenticatedUser(user);
                return;
            }
        }
        if (session.isOnboarded()) {
            startActivity(new Intent(this, SignInActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_splash_onboarding);

        dot1 = findViewById(R.id.dot_1);
        dot2 = findViewById(R.id.dot_2);
        dot3 = findViewById(R.id.dot_3);
        iconContainer = findViewById(R.id.step_icon_container);
        ivIcon = findViewById(R.id.iv_step_icon);
        tvTag = findViewById(R.id.tv_step_tag);
        tvTitle = findViewById(R.id.tv_step_title);
        tvDesc = findViewById(R.id.tv_step_desc);
        btnContinue = findViewById(R.id.btn_continue);

        findViewById(R.id.btn_skip).setOnClickListener(v -> finishOnboarding(session));
        btnContinue.setOnClickListener(v -> {
            if (step < 3) {
                step++;
                renderStep();
            } else {
                finishOnboarding(session);
            }
        });
        renderStep();
    }

    private void renderStep() {
        updateDot(dot1, step == 1);
        updateDot(dot2, step == 2);
        updateDot(dot3, step == 3);

        if (step == 1) {
            iconContainer.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.civicx_primary)));
            ivIcon.setImageResource(R.drawable.ic_camera);
            ivIcon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.civicx_on_primary)));
            tvTag.setText("01 • SCAN & CLASSIFY");
            tvTitle.setText("Turn everyday recycling into verified rewards.");
            tvDesc.setText("Snap a photo or select your waste category to get instant bin guidance and see your CivicCoin reward before you deposit.");
            btnContinue.setText("Continue");
        } else if (step == 2) {
            iconContainer.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.civicx_secondary)));
            ivIcon.setImageResource(R.drawable.ic_qr_scanner);
            ivIcon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.civicx_on_secondary)));
            tvTag.setText("02 • VERIFY AT CIVICBIN");
            tvTitle.setText("Scan bin QR or NFC within 15 meters.");
            tvDesc.setText("Find nearby CivicBins on CivicMap, verify your deposit with GPS proximity, and earn CivicCoins automatically.");
            btnContinue.setText("Continue");
        } else {
            iconContainer.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.civicx_warning_container)));
            ivIcon.setImageResource(R.drawable.ic_award);
            ivIcon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.civicx_on_warning_container)));
            tvTag.setText("03 • UNLOCK TIERS & PERKS");
            tvTitle.setText("Climb leaderboards & redeem local perks.");
            tvDesc.setText("Unlock Silver, Gold, and Diamond CivicCards, compete in neighborhood challenges, and redeem partner vouchers.");
            btnContinue.setText("Get Started with CivicX");
        }
    }

    private void updateDot(View dot, boolean active) {
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) dot.getLayoutParams();
        float density = getResources().getDisplayMetrics().density;
        lp.width = (int) ((active ? 24 : 8) * density);
        lp.height = (int) (8 * density);
        dot.setLayoutParams(lp);
        dot.setBackgroundResource(active ? R.drawable.bg_icon_primary : R.drawable.bg_pill_outlined);
        dot.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this,
                active ? R.color.civicx_primary : R.color.civicx_outline_variant)));
    }

    private void finishOnboarding(JwtSessionManager session) {
        session.setOnboarded(true);
        startActivity(new Intent(this, SignInActivity.class));
        finish();
    }

    private void routeAuthenticatedUser(User user) {
        if ("ADMIN".equalsIgnoreCase(user.role)) {
            startActivity(new Intent(this, AdminConsoleActivity.class));
        } else if ("PARTNER".equalsIgnoreCase(user.role)) {
            startActivity(new Intent(this, PartnerPortalActivity.class));
        } else {
            startActivity(new Intent(this, MainActivity.class));
        }
        finish();
    }
}
