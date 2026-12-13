package com.civicx.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.civicx.app.R;

public class VerificationStatesActivity extends AppCompatActivity {

    private TextView stabEmpty, stabLoading, stabError, stabFlagged;
    private LinearLayout spanelEmpty, spanelLoading, spanelError, spanelFlagged;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_verification_states);

        stabEmpty = findViewById(R.id.stab_empty);
        stabLoading = findViewById(R.id.stab_loading);
        stabError = findViewById(R.id.stab_error);
        stabFlagged = findViewById(R.id.stab_flagged);

        spanelEmpty = findViewById(R.id.spanel_empty);
        spanelLoading = findViewById(R.id.spanel_loading);
        spanelError = findViewById(R.id.spanel_error);
        spanelFlagged = findViewById(R.id.spanel_flagged);

        String errorTitle = getIntent().getStringExtra("error_title");
        String detailMsg = getIntent().getStringExtra("detail_msg");
        String eventCode = getIntent().getStringExtra("event_code");

        if (errorTitle != null) {
            ((TextView) findViewById(R.id.tv_error_title)).setText(errorTitle);
        }
        if (detailMsg != null) {
            ((TextView) findViewById(R.id.tv_error_desc)).setText(detailMsg);
            ((TextView) findViewById(R.id.tv_flagged_reason_desc)).setText(detailMsg);
        }
        if (eventCode != null) {
            ((TextView) findViewById(R.id.tv_flagged_event_id)).setText("Event ID • " + eventCode);
        }

        stabEmpty.setOnClickListener(v -> showState("empty"));
        stabLoading.setOnClickListener(v -> showState("loading"));
        stabError.setOnClickListener(v -> showState("error"));
        stabFlagged.setOnClickListener(v -> showState("flagged"));

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_start_scan).setOnClickListener(v -> {
            startActivity(new Intent(this, TrashScannerActivity.class));
            finish();
        });
        findViewById(R.id.btn_view_bin_map).setOnClickListener(v -> {
            Intent i = new Intent(this, MainActivity.class);
            i.putExtra("tab_id", R.id.nav_map);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
            finish();
        });
        findViewById(R.id.btn_return_home).setOnClickListener(v -> {
            Intent i = new Intent(this, MainActivity.class);
            i.putExtra("tab_id", R.id.nav_home);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
            finish();
        });

        String initial = getIntent().getStringExtra("initial_state");
        showState(initial != null ? initial : "empty");
    }

    private void showState(String state) {
        updateTab(stabEmpty, "empty".equals(state));
        updateTab(stabLoading, "loading".equals(state));
        updateTab(stabError, "error".equals(state));
        updateTab(stabFlagged, "flagged".equals(state));

        spanelEmpty.setVisibility("empty".equals(state) ? View.VISIBLE : View.GONE);
        spanelLoading.setVisibility("loading".equals(state) ? View.VISIBLE : View.GONE);
        spanelError.setVisibility("error".equals(state) ? View.VISIBLE : View.GONE);
        spanelFlagged.setVisibility("flagged".equals(state) ? View.VISIBLE : View.GONE);
    }

    private void updateTab(TextView tab, boolean active) {
        tab.setBackgroundResource(active ? R.drawable.bg_segmented_active : 0);
        tab.setTextColor(ContextCompat.getColor(this,
                active ? R.color.civicx_on_surface : R.color.civicx_on_surface_variant));
    }
}
