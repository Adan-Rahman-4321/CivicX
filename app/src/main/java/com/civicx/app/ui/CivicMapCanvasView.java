package com.civicx.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.model.CivicBin;
import com.civicx.app.model.CleanupEvent;
import com.civicx.app.model.DumpingReport;

import java.util.ArrayList;
import java.util.List;

/**
 * Interactive offline vector map canvas displaying Oak Park streets, user GPS ring,
 * CivicBins, Cleanup Events, and Reported Dumping Sites.
 */
public class CivicMapCanvasView extends View {

    public interface OnPinClickListener {
        void onBinClicked(CivicBin bin);
        void onEventClicked(CleanupEvent event);
        void onDumpingClicked(DumpingReport report);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private List<CivicBin> bins = new ArrayList<>();
    private List<CleanupEvent> events = new ArrayList<>();
    private List<DumpingReport> reports = new ArrayList<>();
    private String filter = "ALL";
    private OnPinClickListener listener;

    private static class HitTarget {
        float x, y;
        String kind;
        Object payload;
    }

    private final List<HitTarget> hitTargets = new ArrayList<>();

    public CivicMapCanvasView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public void setData(List<CivicBin> bins, List<CleanupEvent> events, List<DumpingReport> reports, String filter) {
        this.bins = bins != null ? bins : new ArrayList<>();
        this.events = events != null ? events : new ArrayList<>();
        this.reports = reports != null ? reports : new ArrayList<>();
        this.filter = filter != null ? filter : "ALL";
        invalidate();
    }

    public void setOnPinClickListener(OnPinClickListener listener) {
        this.listener = listener;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;

        hitTargets.clear();

        // Background
        canvas.drawColor(ContextCompat.getColor(getContext(), R.color.civicx_map_bg));

        // Park zone
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(ContextCompat.getColor(getContext(), R.color.civicx_map_park));
        canvas.drawRoundRect(new RectF(w * 0.08f, h * 0.14f, w * 0.56f, h * 0.72f), 28, 28, paint);

        // River strip
        paint.setColor(ContextCompat.getColor(getContext(), R.color.civicx_map_water));
        canvas.drawRect(w * 0.72f, 0, w * 0.84f, h, paint);

        // Street grid
        paint.setColor(ContextCompat.getColor(getContext(), R.color.civicx_map_road));
        paint.setStrokeWidth(10f);
        canvas.drawLine(0, h * 0.30f, w, h * 0.30f, paint);
        canvas.drawLine(0, h * 0.68f, w, h * 0.68f, paint);
        canvas.drawLine(w * 0.32f, 0, w * 0.32f, h, paint);
        canvas.drawLine(w * 0.62f, 0, w * 0.62f, h, paint);

        // User GPS dot + 15m proximity ring
        float ux = projectLng(CivicXRepository.DEFAULT_USER_LNG, w);
        float uy = projectLat(CivicXRepository.DEFAULT_USER_LAT, h);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x33163328);
        canvas.drawCircle(ux, uy, 36f, paint);
        paint.setColor(ContextCompat.getColor(getContext(), R.color.civicx_primary));
        canvas.drawCircle(ux, uy, 11f, paint);

        // Pins
        if ("ALL".equals(filter) || "BIN".equals(filter)) {
            for (CivicBin b : bins) {
                float px = projectLng(b.longitude, w);
                float py = projectLat(b.latitude, h);
                drawPill(canvas, px, py,
                        ContextCompat.getColor(getContext(), R.color.civicx_primary),
                        ContextCompat.getColor(getContext(), R.color.civicx_on_primary),
                        b.binCode.replace("BIN-", ""));
                addHit(px, py, "BIN", b);
            }
        }
        if ("ALL".equals(filter) || "EVENT".equals(filter)) {
            for (CleanupEvent ev : events) {
                float px = projectLng(ev.longitude, w);
                float py = projectLat(ev.latitude, h);
                drawPill(canvas, px, py,
                        ContextCompat.getColor(getContext(), R.color.civicx_secondary),
                        ContextCompat.getColor(getContext(), R.color.civicx_on_secondary),
                        "Cleanup");
                addHit(px, py, "EVENT", ev);
            }
        }
        if ("ALL".equals(filter) || "DUMPING".equals(filter)) {
            for (DumpingReport r : reports) {
                float px = projectLng(r.longitude, w);
                float py = projectLat(r.latitude, h);
                drawPill(canvas, px, py,
                        ContextCompat.getColor(getContext(), R.color.civicx_error),
                        ContextCompat.getColor(getContext(), R.color.civicx_on_error),
                        "Dump " + r.reportCode);
                addHit(px, py, "DUMPING", r);
            }
        }
    }

    private void drawPill(Canvas canvas, float cx, float cy, int bgColor, int fgColor, String label) {
        paint.setTextSize(26f);
        float tw = paint.measureText(label);
        float pw = tw + 28f;
        float ph = 42f;
        float left = Math.max(8f, Math.min(getWidth() - pw - 8f, cx - pw / 2f));
        float top = Math.max(8f, Math.min(getHeight() - ph - 8f, cy - ph / 2f));

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(bgColor);
        canvas.drawRoundRect(new RectF(left, top, left + pw, top + ph), 21f, 21f, paint);

        paint.setColor(fgColor);
        canvas.drawText(label, left + 14f, top + 29f, paint);
    }

    private void addHit(float x, float y, String kind, Object payload) {
        HitTarget t = new HitTarget();
        t.x = x;
        t.y = y;
        t.kind = kind;
        t.payload = payload;
        hitTargets.add(t);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP && listener != null) {
            float tx = event.getX();
            float ty = event.getY();
            for (HitTarget t : hitTargets) {
                if (Math.hypot(tx - t.x, ty - t.y) <= 72f) {
                    if ("BIN".equals(t.kind)) listener.onBinClicked((CivicBin) t.payload);
                    else if ("EVENT".equals(t.kind)) listener.onEventClicked((CleanupEvent) t.payload);
                    else if ("DUMPING".equals(t.kind)) listener.onDumpingClicked((DumpingReport) t.payload);
                    return true;
                }
            }
        }
        return true;
    }

    private float projectLng(double lng, int width) {
        double minLng = -122.4230;
        double maxLng = -122.4150;
        double norm = (lng - minLng) / (maxLng - minLng);
        norm = Math.max(0.08, Math.min(0.92, norm));
        return (float) (norm * width);
    }

    private float projectLat(double lat, int height) {
        double minLat = 37.7720;
        double maxLat = 37.7785;
        double norm = 1.0 - ((lat - minLat) / (maxLat - minLat));
        norm = Math.max(0.12, Math.min(0.88, norm));
        return (float) (norm * height);
    }
}
