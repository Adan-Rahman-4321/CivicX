package com.civicx.app.backend;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.provider.MediaStore;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.label.ImageLabel;
import com.google.mlkit.vision.label.ImageLabeler;
import com.google.mlkit.vision.label.ImageLabeling;
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * On-device waste image classification using Google ML Kit Image Labeling.
 *
 * FRD Requirements satisfied
 * ───────────────────────────
 * FR-2.2  Classify a scanned item into: plastic, metal, paper, glass, general
 *         (AI Phase 2 — this is that implementation; MVP manual fallback kept intact)
 * FR-2.3  Returns disposal guidance text for the detected category
 * FR-2.4  Returns estimated CivicCoin reward so the UI can preview it before deposit
 * FR-2.5  Classification result (category, confidence, timestamp) is logged via
 *         CivicXRepository.logTrashScan() — called by the Activity after this returns
 * FR-4.8  Confidence < threshold triggers "uncertain" result, surfacing manual selector
 *         instead of silently mis-classifying
 *
 * Design
 * ───────
 * • Fully on-device: ML Kit's default Image Labeler model runs locally — no network,
 *   no API key, works offline.
 * • Label → category mapping: a curated keyword table maps the 400+ ML Kit labels to
 *   CivicX's five categories.  Any label not matched falls back to "general".
 * • Confidence threshold: 0.60.  Below that, the result is UNCERTAIN and the caller
 *   should show the manual category selector (FR-2.6).
 * • Singleton pattern: the ImageLabeler instance is expensive to create; reuse it.
 */
public final class WasteClassifierAI {

    private static final String TAG = "WasteClassifierAI";

    // ── Confidence threshold ──────────────────────────────────────────────────
    /** Results below this are marked UNCERTAIN → triggers manual fallback (FR-2.6). */
    public static final float CONFIDENCE_THRESHOLD = 0.60f;

    // ── Category constants (match CivicXRepository waste_categories_config keys) ─
    public static final String CAT_PLASTIC = "plastic";
    public static final String CAT_METAL   = "metal";
    public static final String CAT_PAPER   = "paper";
    public static final String CAT_GLASS   = "glass";
    public static final String CAT_GENERAL = "general";

    // ── Result ────────────────────────────────────────────────────────────────

    public static class ClassificationResult {
        /** One of the five CAT_ constants, or null if status == UNCERTAIN / FAILED. */
        public final String categoryKey;
        /** ML Kit confidence score 0.0–1.0 for the winning label. */
        public final float  confidence;
        /** Human-readable description of the top detected item (e.g. "Plastic bottle"). */
        public final String detectedItem;
        /** Disposal guidance string (FR-2.3). */
        public final String guidance;
        /** Estimated CivicCoin reward for this category (FR-2.4). */
        public final int    estimatedCoins;
        /** Overall status of the classification. */
        public final Status status;
        /** All top ML Kit labels for display/debugging. */
        public final List<String> topLabels;

        public enum Status {
            /** Category identified with confidence ≥ threshold. */
            CONFIDENT,
            /** No label reached threshold — show manual selector (FR-2.6). */
            UNCERTAIN,
            /** Image processing error. */
            FAILED
        }

        ClassificationResult(String categoryKey, float confidence, String detectedItem,
                             String guidance, int estimatedCoins, Status status,
                             List<String> topLabels) {
            this.categoryKey    = categoryKey;
            this.confidence     = confidence;
            this.detectedItem   = detectedItem;
            this.guidance       = guidance;
            this.estimatedCoins = estimatedCoins;
            this.status         = status;
            this.topLabels      = topLabels;
        }
    }

    // ── Callback ──────────────────────────────────────────────────────────────

    public interface ClassificationCallback {
        void onResult(@NonNull ClassificationResult result);
    }

    // ── Singleton ─────────────────────────────────────────────────────────────

    private static WasteClassifierAI instance;
    private final ImageLabeler labeler;

    private WasteClassifierAI() {
        ImageLabelerOptions options = new ImageLabelerOptions.Builder()
                .setConfidenceThreshold(0.40f) // fetch labels ≥ 0.40; we apply 0.60 ourselves
                .build();
        labeler = ImageLabeling.getClient(options);
    }

    public static synchronized WasteClassifierAI getInstance() {
        if (instance == null) {
            instance = new WasteClassifierAI();
        }
        return instance;
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Classify a waste image from a Bitmap.
     * Calls {@code callback} on the calling thread's looper (usually main thread).
     *
     * @param bitmap   Image from camera capture or gallery pick.
     * @param callback Result callback — always called, never null result.
     */
    public void classify(@NonNull Bitmap bitmap, @NonNull ClassificationCallback callback) {
        InputImage image = InputImage.fromBitmap(bitmap, 0);
        processImage(image, callback);
    }

    /**
     * Classify a waste image from a content URI (picked from gallery).
     *
     * @param context  Application context for ContentResolver.
     * @param uri      URI from {@code pickImageLauncher}.
     * @param callback Result callback.
     */
    public void classifyFromUri(@NonNull Context context, @NonNull Uri uri,
                                @NonNull ClassificationCallback callback) {
        try {
            InputImage image = InputImage.fromFilePath(context, uri);
            processImage(image, callback);
        } catch (IOException e) {
            Log.e(TAG, "Failed to load image from URI: " + uri, e);
            callback.onResult(failedResult("Cannot read image: " + e.getMessage()));
        }
    }

    // ── Core processing ───────────────────────────────────────────────────────

    private void processImage(InputImage image, ClassificationCallback callback) {
        labeler.process(image)
                .addOnSuccessListener(labels -> {
                    if (labels.isEmpty()) {
                        callback.onResult(uncertainResult("No objects detected in image."));
                        return;
                    }
                    callback.onResult(buildResult(labels));
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "ML Kit labeling failed", e);
                    callback.onResult(failedResult("AI classification failed: " + e.getMessage()));
                });
    }

    private ClassificationResult buildResult(List<ImageLabel> labels) {
        // Collect top label texts for display
        List<String> topLabels = new ArrayList<>();
        for (ImageLabel lbl : labels) {
            topLabels.add(lbl.getText() + " (" + Math.round(lbl.getConfidence() * 100) + "%)");
            if (topLabels.size() >= 5) break;
        }

        // Find the highest-confidence category match
        String bestCategory  = null;
        float  bestScore     = 0f;
        String bestLabelText = null;

        for (ImageLabel label : labels) {
            String mapped = mapLabelToCategory(label.getText().toLowerCase(Locale.US));
            if (mapped != null && label.getConfidence() > bestScore) {
                bestScore     = label.getConfidence();
                bestCategory  = mapped;
                bestLabelText = label.getText();
            }
        }

        // If nothing mapped, take the top label and assign general
        if (bestCategory == null) {
            ImageLabel top = labels.get(0);
            bestLabelText = top.getText();
            bestScore     = top.getConfidence();
            bestCategory  = CAT_GENERAL;
        }

        // Check confidence threshold
        if (bestScore < CONFIDENCE_THRESHOLD) {
            return new ClassificationResult(
                    bestCategory, bestScore,
                    "Possibly: " + bestLabelText,
                    getGuidance(bestCategory),
                    getCoins(bestCategory),
                    ClassificationResult.Status.UNCERTAIN,
                    topLabels);
        }

        return new ClassificationResult(
                bestCategory, bestScore,
                capitalize(bestLabelText),
                getGuidance(bestCategory),
                getCoins(bestCategory),
                ClassificationResult.Status.CONFIDENT,
                topLabels);
    }

    // ── Label → Category mapping ──────────────────────────────────────────────

    /**
     * Maps ML Kit label text (lowercase) to a CivicX waste category.
     * Returns null if no keyword matches — caller falls back to general.
     *
     * Covers FR-2.2: plastic, metal, paper, glass, general.
     */
    private static String mapLabelToCategory(String label) {
        // Plastic
        if (containsAny(label, PLASTIC_KEYWORDS)) return CAT_PLASTIC;
        // Metal
        if (containsAny(label, METAL_KEYWORDS))   return CAT_METAL;
        // Paper
        if (containsAny(label, PAPER_KEYWORDS))   return CAT_PAPER;
        // Glass
        if (containsAny(label, GLASS_KEYWORDS))   return CAT_GLASS;
        // General / organic / e-waste
        if (containsAny(label, GENERAL_KEYWORDS)) return CAT_GENERAL;
        return null;
    }

    private static final Set<String> PLASTIC_KEYWORDS = new HashSet<>(Arrays.asList(
            "plastic", "bottle", "container", "bag", "packaging", "wrapper", "cup",
            "straw", "lid", "jug", "tub", "film", "polythene", "polyethylene",
            "pet", "hdpe", "pvc", "polypropylene", "polystyrene", "foam",
            "blister", "sachet", "shrink wrap", "cling film", "tupperware"
    ));

    private static final Set<String> METAL_KEYWORDS = new HashSet<>(Arrays.asList(
            "metal", "can", "tin", "aluminum", "aluminium", "steel", "iron",
            "copper", "brass", "bronze", "foil", "wire", "scrap", "nail",
            "bolt", "nut", "spring", "pipe", "tube", "cap", "lid metal",
            "beverage can", "food can", "aerosol"
    ));

    private static final Set<String> PAPER_KEYWORDS = new HashSet<>(Arrays.asList(
            "paper", "cardboard", "newspaper", "magazine", "book", "carton",
            "tissue", "napkin", "receipt", "envelope", "folder", "notebook",
            "box", "packaging paper", "kraft", "corrugated", "paperboard",
            "flyer", "leaflet", "brochure", "document", "text"
    ));

    private static final Set<String> GLASS_KEYWORDS = new HashSet<>(Arrays.asList(
            "glass", "bottle glass", "jar", "window glass", "mirror", "crystal",
            "wine bottle", "beer bottle", "glassware", "tumbler", "vase",
            "flask", "ampoule", "light bulb", "broken glass"
    ));

    private static final Set<String> GENERAL_KEYWORDS = new HashSet<>(Arrays.asList(
            "food", "organic", "fruit", "vegetable", "waste", "trash", "garbage",
            "rubbish", "refuse", "litter", "debris", "electronic", "battery",
            "phone", "cable", "circuit", "textile", "cloth", "clothing",
            "shoe", "leather", "rubber", "tyre", "tire", "wood", "furniture",
            "diaper", "sanitary", "medical", "hazardous", "paint", "chemical"
    ));

    private static boolean containsAny(String text, Set<String> keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) return true;
        }
        return false;
    }

    // ── Category metadata ─────────────────────────────────────────────────────

    /** FR-2.3 — Disposal guidance for each category. */
    private static String getGuidance(String category) {
        switch (category) {
            case CAT_PLASTIC: return "Use the BLUE bin. Rinse containers before depositing. Remove lids and labels if possible.";
            case CAT_METAL:   return "Use the GREY bin. Crush cans to save space. Ensure containers are empty and rinsed.";
            case CAT_PAPER:   return "Use the GREEN bin. Keep paper dry. Flatten cardboard boxes before depositing.";
            case CAT_GLASS:   return "Use the AMBER bin. Handle with care. Do not mix with ceramics or Pyrex.";
            default:          return "Use the BLACK general waste bin. If unsure, check the bin label or ask a CivicX operator.";
        }
    }

    /** FR-2.4 — Estimated CivicCoin reward per category. */
    static int getCoins(String category) {
        switch (category) {
            case CAT_PLASTIC: return 15;
            case CAT_METAL:   return 20;
            case CAT_PAPER:   return 10;
            case CAT_GLASS:   return 18;
            default:          return 5;
        }
    }

    // ── Error result helpers ──────────────────────────────────────────────────

    private static ClassificationResult uncertainResult(String itemDesc) {
        return new ClassificationResult(
                null, 0f, itemDesc, "", 0,
                ClassificationResult.Status.UNCERTAIN,
                Collections.emptyList());
    }

    private static ClassificationResult failedResult(String itemDesc) {
        return new ClassificationResult(
                null, 0f, itemDesc, "", 0,
                ClassificationResult.Status.FAILED,
                Collections.emptyList());
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
