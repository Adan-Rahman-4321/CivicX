package com.civicx.app.ui;

import android.graphics.Color;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.backend.QrCodeGenerator;
import com.civicx.app.model.RedemptionVoucher;

public class RewardVoucherPassActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reward_voucher_pass);

        CivicXRepository repo = new CivicXRepository(this);
        long voucherId = getIntent().getLongExtra("voucher_id", -1L);
        RedemptionVoucher voucher = repo.getVoucherById(voucherId);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_done_wallet).setOnClickListener(v -> finish());

        if (voucher != null) {
            ((TextView) findViewById(R.id.tv_voucher_status)).setText(voucher.status + " Voucher");
            ((TextView) findViewById(R.id.tv_voucher_title)).setText(voucher.rewardTitle);
            ((TextView) findViewById(R.id.tv_voucher_partner)).setText(voucher.partnerName);
            ((TextView) findViewById(R.id.tv_voucher_code)).setText(voucher.voucherCode);
            ((TextView) findViewById(R.id.tv_voucher_cost)).setText("-" + voucher.coinsDeducted + " CivicCoins");
            ((TextView) findViewById(R.id.tv_voucher_valid)).setText(voucher.validUntil);
            ((TextView) findViewById(R.id.tv_voucher_instructions)).setText(
                    "Scan this QR code at any " + voucher.partnerName + " kiosk or show voucher code "
                            + voucher.voucherCode + " to the attendant.");

            ImageView qr = findViewById(R.id.iv_voucher_qr);
            qr.setImageBitmap(QrCodeGenerator.generateQrBitmap(
                    voucher.voucherCode, 260,
                    ContextCompat.getColor(this, R.color.civicx_primary), Color.TRANSPARENT));
        }
    }
}
