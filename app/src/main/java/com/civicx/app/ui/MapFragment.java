package com.civicx.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.backend.GeoUtils;
import com.civicx.app.model.CivicBin;
import com.civicx.app.model.CleanupEvent;
import com.civicx.app.model.DumpingReport;
import com.civicx.app.model.User;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

public class MapFragment extends Fragment {

    private CivicXRepository repo;
    private CivicMapCanvasView mapCanvas;
    private LinearLayout mapResultsContainer, reportSheet;
    private TextView tvMapBalance, chipAll, chipBins, chipEvents, chipDumping, tvDumpingPhotoStatus;
    private EditText etDumpingLocation, etDumpingDesc;

    private String activeFilter = "ALL";
    private String attachedPhotoUri = "sample://dumping_evidence";

    private final ActivityResultLauncher<String> pickEvidenceLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    attachedPhotoUri = uri.toString();
                    tvDumpingPhotoStatus.setText("Photo attached • GPS: 37.7749, -122.4194");
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_civic_map, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        repo = new CivicXRepository(requireContext());

        mapCanvas = view.findViewById(R.id.civic_map_canvas);
        mapResultsContainer = view.findViewById(R.id.map_results_container);
        reportSheet = view.findViewById(R.id.report_sheet);
        tvMapBalance = view.findViewById(R.id.tv_map_balance);
        chipAll = view.findViewById(R.id.chip_all);
        chipBins = view.findViewById(R.id.chip_bins);
        chipEvents = view.findViewById(R.id.chip_events);
        chipDumping = view.findViewById(R.id.chip_dumping);
        etDumpingLocation = view.findViewById(R.id.et_dumping_location);
        etDumpingDesc = view.findViewById(R.id.et_dumping_desc);
        tvDumpingPhotoStatus = view.findViewById(R.id.tv_dumping_photo_status);

        view.findViewById(R.id.pill_balance).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToTab(R.id.nav_wallet);
            }
        });

        view.findViewById(R.id.btn_open_report).setOnClickListener(v ->
                reportSheet.setVisibility(reportSheet.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        view.findViewById(R.id.btn_cancel_report).setOnClickListener(v ->
                reportSheet.setVisibility(View.GONE));
        view.findViewById(R.id.btn_attach_dumping_photo).setOnClickListener(v ->
                pickEvidenceLauncher.launch("image/*"));

        view.findViewById(R.id.btn_submit_dumping).setOnClickListener(v -> {
            User u = repo.getCurrentUser();
            if (u == null) return;
            String loc = etDumpingLocation.getText().toString().trim();
            String desc = etDumpingDesc.getText().toString().trim();
            if (loc.isEmpty()) loc = "Oak Park Corner";
            if (desc.isEmpty()) desc = "Illegal dumping reported via CivicMap.";
            String code = repo.submitDumpingReport(u.id, loc,
                    CivicXRepository.DEFAULT_USER_LAT + 0.0008,
                    CivicXRepository.DEFAULT_USER_LNG - 0.0011,
                    attachedPhotoUri, desc);
            reportSheet.setVisibility(View.GONE);
            etDumpingDesc.setText("");
            Toast.makeText(requireContext(), "Report " + code + " routed to Admin Panel!", Toast.LENGTH_LONG).show();
            refreshMap();
        });

        chipAll.setOnClickListener(v -> setFilter("ALL"));
        chipBins.setOnClickListener(v -> setFilter("BIN"));
        chipEvents.setOnClickListener(v -> setFilter("EVENT"));
        chipDumping.setOnClickListener(v -> setFilter("DUMPING"));

        mapCanvas.setOnPinClickListener(new CivicMapCanvasView.OnPinClickListener() {
            @Override
            public void onBinClicked(CivicBin bin) {
                openBinVerification(bin);
            }

            @Override
            public void onEventClicked(CleanupEvent event) {
                Intent i = new Intent(requireContext(), EventChallengeVerificationActivity.class);
                i.putExtra("mode", "event");
                startActivity(i);
            }

            @Override
            public void onDumpingClicked(DumpingReport report) {
                showDumpingDialog(report);
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshMap();
    }

    private void setFilter(String filter) {
        activeFilter = filter;
        styleChip(chipAll, "ALL".equals(filter));
        styleChip(chipBins, "BIN".equals(filter));
        styleChip(chipEvents, "EVENT".equals(filter));
        styleChip(chipDumping, "DUMPING".equals(filter));
        refreshMap();
    }

    private void styleChip(TextView chip, boolean active) {
        chip.setBackgroundResource(active ? R.drawable.bg_icon_primary : R.drawable.bg_pill_outlined);
        chip.setTextColor(ContextCompat.getColor(requireContext(),
                active ? R.color.civicx_on_primary : R.color.civicx_on_surface));
    }

    private void refreshMap() {
        User u = repo.getCurrentUser();
        if (u != null) {
            tvMapBalance.setText(NumberFormat.getNumberInstance(Locale.US).format(u.walletBalance));
        }

        List<CivicBin> bins = repo.getActiveBins();
        List<CleanupEvent> events = repo.getCleanupEvents();
        List<DumpingReport> reports = repo.getDumpingReports();
        int totalCount = bins.size() + events.size() + reports.size();
        chipAll.setText("All (" + totalCount + ")");

        mapCanvas.setData(bins, events, reports, activeFilter);
        mapResultsContainer.removeAllViews();

        if ("ALL".equals(activeFilter) || "BIN".equals(activeFilter)) {
            for (CivicBin b : bins) {
                double dist = GeoUtils.haversineMeters(
                        CivicXRepository.DEFAULT_USER_LAT, CivicXRepository.DEFAULT_USER_LNG,
                        b.latitude, b.longitude);
                View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_map_result, mapResultsContainer, false);
                bindRow(row, R.drawable.ic_bin, R.color.civicx_surface_variant, R.color.civicx_primary,
                        b.name, b.acceptedCategories + " • " + b.binType,
                        GeoUtils.formatDistance(dist), R.color.civicx_primary);
                row.setOnClickListener(v -> openBinVerification(b));
                mapResultsContainer.addView(row);
            }
        }

        if ("ALL".equals(activeFilter) || "EVENT".equals(activeFilter)) {
            for (CleanupEvent ev : events) {
                View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_map_result, mapResultsContainer, false);
                bindRow(row, R.drawable.ic_groups, R.color.civicx_secondary_container, R.color.civicx_on_secondary_container,
                        ev.title, ev.scheduleLabel + " • " + ev.locationName,
                        "+" + ev.rewardCoins, R.color.civicx_secondary);
                row.setOnClickListener(v -> {
                    Intent i = new Intent(requireContext(), EventChallengeVerificationActivity.class);
                    i.putExtra("mode", "event");
                    startActivity(i);
                });
                mapResultsContainer.addView(row);
            }
        }

        if ("ALL".equals(activeFilter) || "DUMPING".equals(activeFilter)) {
            for (DumpingReport r : reports) {
                double dist = GeoUtils.haversineMeters(
                        CivicXRepository.DEFAULT_USER_LAT, CivicXRepository.DEFAULT_USER_LNG,
                        r.latitude, r.longitude);
                View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_map_result, mapResultsContainer, false);
                bindRow(row, R.drawable.ic_warning, R.color.civicx_error_container, R.color.civicx_on_error_container,
                        "Dumping Report " + r.reportCode, r.status + " • " + r.locationLabel,
                        GeoUtils.formatDistance(dist), R.color.civicx_on_surface_variant);
                row.setOnClickListener(v -> showDumpingDialog(r));
                mapResultsContainer.addView(row);
            }
        }
    }

    private void bindRow(View row, int iconRes, int bgTintRes, int iconTintRes,
                         String title, String subtitle, String rightText, int rightColorRes) {
        FrameLayout bg = row.findViewById(R.id.map_item_icon_bg);
        ImageView iv = row.findViewById(R.id.iv_map_item_icon);
        TextView tvTitle = row.findViewById(R.id.tv_map_item_title);
        TextView tvSub = row.findViewById(R.id.tv_map_item_subtitle);
        TextView tvRight = row.findViewById(R.id.tv_map_item_right);

        bg.setBackgroundTintList(ContextCompat.getColorStateList(requireContext(), bgTintRes));
        iv.setImageResource(iconRes);
        iv.setColorFilter(ContextCompat.getColor(requireContext(), iconTintRes));
        tvTitle.setText(title);
        tvSub.setText(subtitle);
        tvRight.setText(rightText);
        tvRight.setTextColor(ContextCompat.getColor(requireContext(), rightColorRes));
    }

    private void openBinVerification(CivicBin bin) {
        Intent i = new Intent(requireContext(), BinVerificationActivity.class);
        i.putExtra("bin_code", bin.binCode);
        startActivity(i);
    }

    private void showDumpingDialog(DumpingReport r) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Illegal Dumping Report " + r.reportCode)
                .setMessage("Location: " + r.locationLabel
                        + "\nStatus: " + r.status
                        + "\nReporter: " + r.reporterCivicId
                        + "\nDetails: " + (r.description != null ? r.description : "Photo evidence attached."))
                .setPositiveButton("Close", null)
                .show();
    }
}
