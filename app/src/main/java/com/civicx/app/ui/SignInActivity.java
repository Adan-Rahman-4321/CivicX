package com.civicx.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.backend.FirebaseAuthManager;
import com.civicx.app.model.User;
import com.google.firebase.auth.FirebaseUser;

/**
 * Sign-In / Register screen.
 *
 * Authentication is now handled by Firebase Auth:
 *   • Email + Password  → FirebaseAuth.signInWithEmailAndPassword / createUserWithEmailAndPassword
 *   • Google Sign-In    → GoogleSignInClient → FirebaseAuth credential
 *
 * After Firebase confirms the identity, createOrSyncFirebaseUser() links (or creates)
 * the local SQLite user record so all app data continues to work offline.
 */
public class SignInActivity extends AppCompatActivity {

    private FirebaseAuthManager firebaseAuth;
    private CivicXRepository repo;

    // UI
    private TextView tabSignIn, tabRegister;
    private LinearLayout panelSignIn, panelRegister;
    private EditText etSignInEmail, etSignInPassword;
    private EditText etRegName, etRegEmail, etRegArea, etRegPassword, etRegConfirmPassword;
    private ProgressBar progressBar;
    private boolean passwordVisible = false;

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sign_in);

        firebaseAuth = FirebaseAuthManager.getInstance(this);
        repo = new CivicXRepository(this);

        bindViews();
        setupListeners();
    }

    // ── View binding ──────────────────────────────────────────────────────────

    private void bindViews() {
        tabSignIn    = findViewById(R.id.tab_signin);
        tabRegister  = findViewById(R.id.tab_register);
        panelSignIn  = findViewById(R.id.panel_signin);
        panelRegister = findViewById(R.id.panel_register);

        etSignInEmail    = findViewById(R.id.et_signin_email);
        etSignInPassword = findViewById(R.id.et_signin_password);

        etRegName            = findViewById(R.id.et_reg_name);
        etRegEmail           = findViewById(R.id.et_reg_email);
        etRegArea            = findViewById(R.id.et_reg_area);
        etRegPassword        = findViewById(R.id.et_reg_password);
        etRegConfirmPassword = findViewById(R.id.et_reg_confirm_password);

        // ProgressBar — optional: add android:id="@+id/progress_signin" to layout
        progressBar = findViewById(R.id.progress_signin);
    }

    // ── Listeners ─────────────────────────────────────────────────────────────

    private void setupListeners() {
        tabSignIn.setOnClickListener(v   -> switchAuthTab(true));
        tabRegister.setOnClickListener(v -> switchAuthTab(false));

        // Password toggle
        View btnToggle = findViewById(R.id.btn_toggle_pass);
        if (btnToggle != null) {
            btnToggle.setOnClickListener(v -> {
                passwordVisible = !passwordVisible;
                etSignInPassword.setInputType(passwordVisible
                        ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                        : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                etSignInPassword.setSelection(etSignInPassword.getText().length());
            });
        }

        // Forgot password
        View btnForgot = findViewById(R.id.btn_forgot_password);
        if (btnForgot != null) {
            btnForgot.setOnClickListener(v ->
                    startActivity(new Intent(this, ForgotPasswordActivity.class)));
        }

        // ── Sign In (Firebase Email/Password) ─────────────────────────────
        findViewById(R.id.btn_signin_submit).setOnClickListener(v -> handleEmailSignIn());

        // ── Register (Firebase Email/Password) ───────────────────────────
        findViewById(R.id.btn_register_submit).setOnClickListener(v -> handleEmailRegister());

        // ── Google Sign-In ────────────────────────────────────────────────
        View btnGoogle = findViewById(R.id.btn_oauth_google);
        if (btnGoogle != null) {
            btnGoogle.setOnClickListener(v -> {
                setLoading(true);
                startActivityForResult(
                        firebaseAuth.getGoogleSignInIntent(),
                        FirebaseAuthManager.RC_GOOGLE_SIGN_IN);
            });
        }

        // ── Demo buttons (bypass Firebase — uses local seed data) ─────────
        View btnDemoCitizen = findViewById(R.id.btn_demo_citizen);
        View btnDemoAdmin   = findViewById(R.id.btn_demo_admin);
        View btnDemoPartner = findViewById(R.id.btn_demo_partner);
        if (btnDemoCitizen != null) btnDemoCitizen.setOnClickListener(v -> demoLogin("CITIZEN"));
        if (btnDemoAdmin   != null) btnDemoAdmin.setOnClickListener(v   -> demoLogin("ADMIN"));
        if (btnDemoPartner != null) btnDemoPartner.setOnClickListener(v -> demoLogin("PARTNER"));
    }

    // ── Email Sign-In ─────────────────────────────────────────────────────────

    private void handleEmailSignIn() {
        String email = etSignInEmail.getText().toString().trim();
        String pass  = etSignInPassword.getText().toString();

        if (email.isEmpty()) { etSignInEmail.setError("Email is required"); etSignInEmail.requestFocus(); return; }
        if (pass.isEmpty())  { etSignInPassword.setError("Password is required"); etSignInPassword.requestFocus(); return; }

        setLoading(true);

        firebaseAuth.signInWithEmail(email, pass, new FirebaseAuthManager.AuthCallback() {
            @Override public void onSuccess(FirebaseUser firebaseUser) {
                syncAndNavigate(firebaseUser);
            }
            @Override public void onFailure(String errorMessage) {
                setLoading(false);
                Toast.makeText(SignInActivity.this, errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    // ── Email Register ────────────────────────────────────────────────────────

    private void handleEmailRegister() {
        String name        = etRegName.getText().toString().trim();
        String email       = etRegEmail.getText().toString().trim();
        String area        = etRegArea.getText().toString().trim();
        String pass        = etRegPassword.getText().toString();
        String confirmPass = etRegConfirmPassword.getText().toString();

        if (name.isEmpty())        { etRegName.setError("Name is required"); etRegName.requestFocus(); return; }
        if (email.isEmpty())       { etRegEmail.setError("Email is required"); etRegEmail.requestFocus(); return; }
        if (pass.length() < 6)    { etRegPassword.setError("Password must be at least 6 characters"); etRegPassword.requestFocus(); return; }
        if (!pass.equals(confirmPass)) {
            etRegConfirmPassword.setError("Passwords do not match");
            etRegConfirmPassword.requestFocus();
            return;
        }

        setLoading(true);

        // Store name + area for use once Firebase confirms registration
        final String finalName = name;
        final String finalArea = area;

        firebaseAuth.registerWithEmail(email, pass, new FirebaseAuthManager.AuthCallback() {
            @Override public void onSuccess(FirebaseUser firebaseUser) {
                // Create the local SQLite record with the display name
                User local = repo.createOrSyncFirebaseUser(
                        firebaseUser.getUid(), email, finalName);
                // Also store area in the local record if provided
                if (local != null && !finalArea.isEmpty()) {
                    repo.updateUserArea(local.id, finalArea);
                }
                setLoading(false);
                if (local != null) {
                    Toast.makeText(SignInActivity.this,
                            "Account created! CivicID: " + local.civicId,
                            Toast.LENGTH_LONG).show();
                    openDestinationForUser(local);
                } else {
                    Toast.makeText(SignInActivity.this,
                            "Account created on Firebase but local sync failed.",
                            Toast.LENGTH_SHORT).show();
                }
            }
            @Override public void onFailure(String errorMessage) {
                setLoading(false);
                Toast.makeText(SignInActivity.this, errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    // ── Google Sign-In result ─────────────────────────────────────────────────

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FirebaseAuthManager.RC_GOOGLE_SIGN_IN) {
            firebaseAuth.handleGoogleSignInResult(data, new FirebaseAuthManager.AuthCallback() {
                @Override public void onSuccess(FirebaseUser firebaseUser) {
                    syncAndNavigate(firebaseUser);
                }
                @Override public void onFailure(String errorMessage) {
                    setLoading(false);
                    Toast.makeText(SignInActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                }
            });
        }
    }

    // ── Demo login (local SQLite only, no Firebase) ───────────────────────────

    private void demoLogin(String role) {
        User u = repo.signInDemoByRole(role);
        if (u != null) openDestinationForUser(u);
        else Toast.makeText(this, "Demo user not found.", Toast.LENGTH_SHORT).show();
    }

    // ── Shared helpers ────────────────────────────────────────────────────────

    /**
     * Sync the Firebase user to the local SQLite DB, then navigate.
     * Called after any successful Firebase sign-in (email or Google).
     */
    private void syncAndNavigate(FirebaseUser firebaseUser) {
        User local = repo.createOrSyncFirebaseUser(
                firebaseUser.getUid(),
                firebaseUser.getEmail(),
                firebaseUser.getDisplayName());
        setLoading(false);
        if (local == null) {
            Toast.makeText(this, "Sign-in succeeded but local sync failed.", Toast.LENGTH_SHORT).show();
            return;
        }
        openDestinationForUser(local);
    }

    private void openDestinationForUser(User user) {
        Intent intent;
        if ("ADMIN".equalsIgnoreCase(user.role)) {
            intent = new Intent(this, AdminConsoleActivity.class);
        } else if ("PARTNER".equalsIgnoreCase(user.role)) {
            intent = new Intent(this, PartnerPortalActivity.class);
        } else {
            intent = new Intent(this, MainActivity.class);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    private void switchAuthTab(boolean signIn) {
        tabSignIn.setBackgroundResource(signIn ? R.drawable.bg_segmented_active : 0);
        tabSignIn.setTextColor(ContextCompat.getColor(this,
                signIn ? R.color.civicx_on_surface : R.color.civicx_on_surface_variant));
        tabRegister.setBackgroundResource(!signIn ? R.drawable.bg_segmented_active : 0);
        tabRegister.setTextColor(ContextCompat.getColor(this,
                !signIn ? R.color.civicx_on_surface : R.color.civicx_on_surface_variant));
        panelSignIn.setVisibility(signIn ? View.VISIBLE : View.GONE);
        panelRegister.setVisibility(signIn ? View.GONE : View.VISIBLE);
    }

    private void setLoading(boolean loading) {
        if (progressBar != null) progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        findViewById(R.id.btn_signin_submit).setEnabled(!loading);
        findViewById(R.id.btn_register_submit).setEnabled(!loading);
    }
}
