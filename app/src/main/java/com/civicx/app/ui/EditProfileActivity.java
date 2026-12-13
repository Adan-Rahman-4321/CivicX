package com.civicx.app.ui;

import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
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
import com.civicx.app.model.User;
import com.civicx.app.model.WalletTransaction;

import java.util.List;

public class EditProfileActivity extends AppCompatActivity {

    private CivicXRepository repo;
    private EditText etName, etArea, etContact;
    private TextView tvHeaderName, tvSaveMsg;
    private ImageView ivAvatar;
    private LinearLayout logContainer;
    private String selectedAvatarUri;

    private final ActivityResultLauncher<String> pickAvatarLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    selectedAvatarUri = uri.toString();
                    ivAvatar.setImageURI(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_profile_activity_log);

        repo = new CivicXRepository(this);
        etName = findViewById(R.id.et_edit_name);
        etArea = findViewById(R.id.et_edit_area);
        etContact = findViewById(R.id.et_edit_contact);
        tvHeaderName = findViewById(R.id.tv_edit_header_name);
        tvSaveMsg = findViewById(R.id.tv_save_msg);
        ivAvatar = findViewById(R.id.iv_edit_avatar);
        logContainer = findViewById(R.id.activity_log_container);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_change_photo).setOnClickListener(v -> pickAvatarLauncher.launch("image/*"));

        User user = repo.getCurrentUser();
        if (user != null) {
            tvHeaderName.setText(user.fullName);
            etName.setText(user.fullName);
            etArea.setText(user.locationArea);
            etContact.setText(user.contactInfo != null ? user.contactInfo : user.emailOrPhone);
            if (user.avatarUri != null) {
                try {
                    ivAvatar.setImageURI(Uri.parse(user.avatarUri));
                } catch (Exception ignored) {
                }
            }
            populateActivityLog(user.id);
        }

        findViewById(R.id.btn_save_profile).setOnClickListener(v -> {
            User u = repo.getCurrentUser();
            if (u == null) return;
            String name = etName.getText().toString().trim();
            String area = etArea.getText().toString().trim();
            String contact = etContact.getText().toString().trim();
            if (name.isEmpty() || area.isEmpty()) {
                Toast.makeText(this, "Name and location are required.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (repo.updateProfile(u.id, name, area, contact, selectedAvatarUri)) {
                tvHeaderName.setText(name);
                tvSaveMsg.setVisibility(View.VISIBLE);
            }
        });
    }

    private void populateActivityLog(long userId) {
        logContainer.removeAllViews();
        List<WalletTransaction> txs = repo.getUserTransactions(userId);
        for (WalletTransaction tx : txs) {
            View row = LayoutInflater.from(this).inflate(R.layout.item_transaction_row, logContainer, false);
            TextView title = row.findViewById(R.id.tv_tx_title);
            TextView meta = row.findViewById(R.id.tv_tx_meta);
            TextView amount = row.findViewById(R.id.tv_tx_amount);
            title.setText(tx.title);
            meta.setText(tx.sourceDetail + " • " + CivicXRepository.formatRelativeTime(tx.createdAt));
            boolean isCredit = "CREDIT".equals(tx.txType);
            amount.setText((isCredit ? "+" : "-") + tx.amount);
            amount.setTextColor(ContextCompat.getColor(this,
                    isCredit ? R.color.civicx_success : R.color.civicx_secondary));
            logContainer.addView(row);
        }
    }
}
