package com.civicx.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;

/**
 * Reset Password screen.
 * Receives the user's email via Intent extra, asks for a new password
 * and a confirmation field, validates both, then commits the change.
 *
 * Layout: LinearLayout  (demonstrates one of the three required layout types)
 */
public class ResetPasswordActivity extends AppCompatActivity {

    public static final String EXTRA_EMAIL = "extra_email";

    private EditText etNewPassword;
    private EditText etConfirmPassword;
    private boolean passwordVisible = false;
    private String email;
    private CivicXRepository repo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reset_password);

        repo = new CivicXRepository(this);
        email = getIntent().getStringExtra(EXTRA_EMAIL);

        // Show which account is being reset
        TextView tvEmail = findViewById(R.id.tv_rp_email);
        if (!TextUtils.isEmpty(email)) {
            tvEmail.setText(email);
        }

        // Back arrow
        ImageView btnBack = findViewById(R.id.btn_rp_back);
        btnBack.setOnClickListener(v -> finish());

        etNewPassword     = findViewById(R.id.et_rp_new_password);
        etConfirmPassword = findViewById(R.id.et_rp_confirm_password);

        // Password visibility toggle
        ImageView btnToggle = findViewById(R.id.btn_rp_toggle_pass);
        btnToggle.setOnClickListener(v -> {
            passwordVisible = !passwordVisible;
            int inputType = passwordVisible
                    ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                    : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            etNewPassword.setInputType(inputType);
            etConfirmPassword.setInputType(inputType);
            etNewPassword.setSelection(etNewPassword.getText().length());
            etConfirmPassword.setSelection(etConfirmPassword.getText().length());
        });

        // Reset button
        findViewById(R.id.btn_rp_submit).setOnClickListener(v -> handleReset());
    }

    private void handleReset() {
        String newPass     = etNewPassword.getText().toString();
        String confirmPass = etConfirmPassword.getText().toString();

        // Validation — password length
        if (newPass.length() < 6) {
            etNewPassword.setError(getString(R.string.error_password_too_short));
            etNewPassword.requestFocus();
            return;
        }

        // Validation — passwords must match
        if (!newPass.equals(confirmPass)) {
            etConfirmPassword.setError(getString(R.string.error_passwords_no_match));
            etConfirmPassword.requestFocus();
            return;
        }

        // Commit the new password via the repository
        boolean success = repo.resetPassword(email, newPass);
        if (success) {
            Toast.makeText(this, getString(R.string.rp_success_msg), Toast.LENGTH_SHORT).show();
            // Go back to Sign In, clearing the back stack
            Intent intent = new Intent(this, SignInActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        } else {
            Toast.makeText(this, getString(R.string.rp_error_msg), Toast.LENGTH_SHORT).show();
        }
    }
}
