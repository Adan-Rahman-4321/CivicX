package com.civicx.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.civicx.app.R;
import com.civicx.app.backend.FirebaseAuthManager;

/**
 * Forgot Password screen.
 *
 * Firebase Auth sends the official password-reset email to the user's inbox.
 * The user clicks the link in that email to set a new password on Firebase's
 * hosted page — no manual "new password" entry required in the app.
 *
 * Layout: ConstraintLayout
 */
public class ForgotPasswordActivity extends AppCompatActivity {

    private EditText etEmail;
    private FirebaseAuthManager firebaseAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        firebaseAuth = FirebaseAuthManager.getInstance(this);
        etEmail = findViewById(R.id.et_fp_email);

        ImageView btnBack = findViewById(R.id.btn_fp_back);
        if (btnBack != null) btnBack.setOnClickListener(v -> finish());

        TextView tvBackSignIn = findViewById(R.id.tv_fp_back_signin);
        if (tvBackSignIn != null) tvBackSignIn.setOnClickListener(v -> finish());

        findViewById(R.id.btn_fp_send).setOnClickListener(v -> handleSend());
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

        // Firebase sends a real password-reset email
        firebaseAuth.sendPasswordResetEmail(email, new FirebaseAuthManager.VoidCallback() {
            @Override public void onSuccess() {
                Toast.makeText(ForgotPasswordActivity.this,
                        "Reset link sent to " + email + ". Check your inbox.",
                        Toast.LENGTH_LONG).show();
                // Go back to Sign In
                Intent i = new Intent(ForgotPasswordActivity.this, SignInActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(i);
                finish();
            }
            @Override public void onFailure(String errorMessage) {
                Toast.makeText(ForgotPasswordActivity.this,
                        errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }
}
