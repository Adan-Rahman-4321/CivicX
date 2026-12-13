package com.civicx.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.model.User;

public class SignInActivity extends AppCompatActivity {

    private CivicXRepository repo;
    private TextView tabSignIn, tabRegister;
    private LinearLayout panelSignIn, panelRegister, recoveryBox;
    private EditText etSignInEmail, etSignInPassword;
    private EditText etRegName, etRegEmail, etRegArea, etRegPassword, etRegConfirmPassword;
    private EditText etRecoveryEmail, etRecoveryNewPass;
    private boolean passwordVisible = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sign_in);
        repo = new CivicXRepository(this);

        tabSignIn = findViewById(R.id.tab_signin);
        tabRegister = findViewById(R.id.tab_register);
        panelSignIn = findViewById(R.id.panel_signin);
        panelRegister = findViewById(R.id.panel_register);
        recoveryBox = findViewById(R.id.recovery_box);

        etSignInEmail = findViewById(R.id.et_signin_email);
        etSignInPassword = findViewById(R.id.et_signin_password);
        etRegName = findViewById(R.id.et_reg_name);
        etRegEmail = findViewById(R.id.et_reg_email);
        etRegArea = findViewById(R.id.et_reg_area);
        etRegPassword = findViewById(R.id.et_reg_password);
        etRegConfirmPassword = findViewById(R.id.et_reg_confirm_password);
        etRecoveryEmail = findViewById(R.id.et_recovery_email);
        etRecoveryNewPass = findViewById(R.id.et_recovery_new_pass);

        tabSignIn.setOnClickListener(v -> switchAuthTab(true));
        tabRegister.setOnClickListener(v -> switchAuthTab(false));

        findViewById(R.id.btn_toggle_pass).setOnClickListener(v -> {
            passwordVisible = !passwordVisible;
            etSignInPassword.setInputType(passwordVisible
                    ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                    : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD));
            etSignInPassword.setSelection(etSignInPassword.getText().length());
        });

        findViewById(R.id.btn_forgot_password).setOnClickListener(v ->
                startActivity(new Intent(this, ForgotPasswordActivity.class)));
        findViewById(R.id.btn_close_recovery).setOnClickListener(v -> recoveryBox.setVisibility(View.GONE));

        findViewById(R.id.btn_send_recovery).setOnClickListener(v -> {
            String email = etRecoveryEmail.getText().toString().trim();
            String newPass = etRecoveryNewPass.getText().toString().trim();
            if (email.isEmpty() || newPass.length() < 4) {
                Toast.makeText(this, "Enter registered email and new password (4+ chars).", Toast.LENGTH_SHORT).show();
                return;
            }
            if (repo.resetPassword(email, newPass)) {
                Toast.makeText(this, "Password reset! You can now sign in.", Toast.LENGTH_SHORT).show();
                etSignInEmail.setText(email);
                etSignInPassword.setText(newPass);
                recoveryBox.setVisibility(View.GONE);
            } else {
                Toast.makeText(this, "Account not found for that email/phone.", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btn_signin_submit).setOnClickListener(v -> {
            String email = etSignInEmail.getText().toString().trim();
            String pass = etSignInPassword.getText().toString();
            if (email.isEmpty() || pass.isEmpty()) {
                Toast.makeText(this, "Enter email/phone and password.", Toast.LENGTH_SHORT).show();
                return;
            }
            User user = repo.signIn(email, pass);
            if (user == null) {
                Toast.makeText(this, "Invalid credentials or banned account.", Toast.LENGTH_SHORT).show();
                return;
            }
            openDestinationForUser(user);
        });

        findViewById(R.id.btn_register_submit).setOnClickListener(v -> {
            String name = etRegName.getText().toString().trim();
            String email = etRegEmail.getText().toString().trim();
            String area = etRegArea.getText().toString().trim();
            String pass = etRegPassword.getText().toString();
            String confirmPass = etRegConfirmPassword.getText().toString();
            if (name.isEmpty() || email.isEmpty() || pass.length() < 4) {
                Toast.makeText(this, "Fill name, email/mobile, and password (4+ chars).", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!pass.equals(confirmPass)) {
                Toast.makeText(this, "Passwords do not match.", Toast.LENGTH_SHORT).show();
                etRegConfirmPassword.setError("Passwords do not match");
                etRegConfirmPassword.requestFocus();
                return;
            }
            User created = repo.registerUser(name, email, area, pass, "EMAIL");
            if (created == null) {
                Toast.makeText(this, "An account already exists with this email/mobile.", Toast.LENGTH_SHORT).show();
                return;
            }
            Toast.makeText(this, "CivicID issued: " + created.civicId, Toast.LENGTH_LONG).show();
            openDestinationForUser(created);
        });

        findViewById(R.id.btn_oauth_google).setOnClickListener(v -> {
            User oauthUser = repo.registerUser("Adan Rahman", "adan.rahman@civicx.org",
                    "Oak Park District", "civicx123", "GOOGLE");
            if (oauthUser != null) openDestinationForUser(oauthUser);
        });

        findViewById(R.id.btn_oauth_apple).setOnClickListener(v -> {
            User oauthUser = repo.registerUser("Jordan Civic", "jordan.apple@civicx.org",
                    "Oak Park District", "oauth_apple", "APPLE");
            if (oauthUser != null) openDestinationForUser(oauthUser);
        });

        findViewById(R.id.btn_demo_citizen).setOnClickListener(v -> {
            User u = repo.signInDemoByRole("CITIZEN");
            if (u != null) openDestinationForUser(u);
        });
        findViewById(R.id.btn_demo_admin).setOnClickListener(v -> {
            User u = repo.signInDemoByRole("ADMIN");
            if (u != null) openDestinationForUser(u);
        });
        findViewById(R.id.btn_demo_partner).setOnClickListener(v -> {
            User u = repo.signInDemoByRole("PARTNER");
            if (u != null) openDestinationForUser(u);
        });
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

    private void openDestinationForUser(User user) {
        Intent intent;
        if ("ADMIN".equalsIgnoreCase(user.role)) {
            intent = new Intent(this, AdminConsoleActivity.class);
        } else if ("PARTNER".equalsIgnoreCase(user.role)) {
            intent = new Intent(this, PartnerPortalActivity.class);
        } else {
            intent = new Intent(this, MainActivity.class);
        }
        startActivity(intent);
        finish();
    }
}
