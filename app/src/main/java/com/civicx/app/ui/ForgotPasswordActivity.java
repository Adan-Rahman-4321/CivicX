package com.civicx.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;

/**
 * Forgot Password screen.
 * User enters their registered email address; the app simulates sending a
 * recovery link and then opens ResetPasswordActivity with the email pre-filled.
 *
 * Layout: ConstraintLayout  (demonstrates one of the three required layout types)
 */
public class ForgotPasswordActivity extends AppCompatActivity {

    private EditText etEmail;
    private CivicXRepository repo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        repo = new CivicXRepository(this);

        etEmail = findViewById(R.id.et_fp_email);

        // Back arrow
        ImageView btnBack = findViewById(R.id.btn_fp_back);
        btnBack.setOnClickListener(v -> finish());

        // "Send Reset Link" button
        findViewById(R.id.btn_fp_send).setOnClickListener(v -> handleSend());

        // "Back to Sign In" text link
        TextView tvBackSignIn = findViewById(R.id.tv_fp_back_signin);
        tvBackSignIn.setOnClickListener(v -> finish());
    }

    private void handleSend() {
        String email = etEmail.getText().toString().trim();

        if (TextUtils.isEmpty(email)) {
            etEmail.setError(getString(R.string.error_email_required));
            etEmail.requestFocus();
            return;
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError(getString(R.string.error_email_invalid));
            etEmail.requestFocus();
            return;
        }

        // Simulate checking if the email exists in the local DB
        boolean emailExists = repo.emailExists(email);
        if (!emailExists) {
            // Show a neutral message so we don't expose whether the account exists
            Toast.makeText(this,
                    getString(R.string.fp_recovery_sent_msg),
                    Toast.LENGTH_LONG).show();
            // Still navigate so the demo flow works end-to-end
        } else {
            Toast.makeText(this,
                    getString(R.string.fp_recovery_sent_msg),
                    Toast.LENGTH_LONG).show();
        }

        // Navigate to Reset Password screen, passing the email
        Intent intent = new Intent(this, ResetPasswordActivity.class);
        intent.putExtra(ResetPasswordActivity.EXTRA_EMAIL, email);
        startActivity(intent);
        finish();
    }
}
