package com.civicx.app.backend;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import androidx.core.content.FileProvider;

import com.civicx.app.model.User;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Renders shareable Card Post, Leaderboard Post, and Impact Post PNGs (FR-7.3, FR-11.1 to FR-11.4).
 */
public final class SocialCardRenderer {

    private SocialCardRenderer() {
    }

    public static Bitmap renderCardPost(User user, int rank) {
        int w = 1080;
        int h = 680;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(Color.parseColor("#163328"));
        c.drawRoundRect(new RectF(0, 0, w, h), 36, 36, bg);

        Paint mono = new Paint(Paint.ANTI_ALIAS_FLAG);
        mono.setColor(Color.parseColor("#D7F8E7"));
        mono.setTypeface(Typeface.MONOSPACE);
        mono.setTextSize(28);
        c.drawText("CIVICX • " + user.tier.toUpperCase(Locale.US) + " CITIZEN", 64, 96, mono);

        Paint badgeBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        badgeBg.setColor(Color.parseColor("#FEF3C7"));
        c.drawRoundRect(new RectF(w - 280, 56, w - 64, 114), 29, 29, badgeBg);

        Paint badgeTxt = new Paint(Paint.ANTI_ALIAS_FLAG);
        badgeTxt.setColor(Color.parseColor("#78350F"));
        badgeTxt.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        badgeTxt.setTextSize(26);
        c.drawText(user.streakCount + "d Streak", w - 244, 94, badgeTxt);

        Paint title = new Paint(Paint.ANTI_ALIAS_FLAG);
        title.setColor(Color.WHITE);
        title.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        title.setTextSize(54);
        c.drawText(user.fullName, 64, 240, title);

        mono.setTextSize(30);
        c.drawText(user.civicId + " • " + user.locationArea, 64, 296, mono);

        Paint divider = new Paint();
        divider.setColor(Color.parseColor("#33FFFFFF"));
        c.drawLine(64, 380, w - 64, 380, divider);

        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        drawStat(c, "CivicScore", nf.format(user.civicScore), 64, 460);
        drawStat(c, "Verified Actions", nf.format(user.verifiedActionsCount), 410, 460);
        drawStat(c, "Area Rank", "#" + rank, 760, 460);

        mono.setTextSize(24);
        c.drawText("Verified via CivicX Platform", 64, h - 56, mono);
        return bmp;
    }

    public static Bitmap renderLeaderboardPost(User user, int weeklyCoins, int rank) {
        int w = 1080;
        int h = 640;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(Color.parseColor("#AC3400"));
        c.drawRoundRect(new RectF(0, 0, w, h), 36, 36, bg);

        Paint mono = new Paint(Paint.ANTI_ALIAS_FLAG);
        mono.setColor(Color.parseColor("#FFDBD0"));
        mono.setTypeface(Typeface.MONOSPACE);
        mono.setTextSize(28);
        c.drawText("WEEKLY " + user.locationArea.toUpperCase(Locale.US) + " STANDINGS", 64, 108, mono);

        Paint hero = new Paint(Paint.ANTI_ALIAS_FLAG);
        hero.setColor(Color.WHITE);
        hero.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        hero.setTextSize(72);
        c.drawText("#" + rank + " in " + user.locationArea, 64, 248, hero);

        Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
        body.setColor(Color.parseColor("#FFECE6"));
        body.setTextSize(34);
        c.drawText(NumberFormat.getNumberInstance(Locale.US).format(weeklyCoins)
                + " CivicCoins earned this week in " + user.tier + " League.", 64, 336, body);

        Paint divider = new Paint();
        divider.setColor(Color.parseColor("#33FFFFFF"));
        c.drawLine(64, 460, w - 64, 460, divider);

        mono.setColor(Color.WHITE);
        c.drawText(user.fullName, 64, 540, mono);
        c.drawText("CivicX Verified", w - 320, 540, mono);
        return bmp;
    }

    public static Bitmap renderImpactPost(int totalActions, String areaLabel) {
        int w = 1080;
        int h = 640;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(Color.WHITE);
        c.drawRoundRect(new RectF(0, 0, w, h), 36, 36, bg);

        Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(8);
        border.setColor(Color.parseColor("#163328"));
        c.drawRoundRect(new RectF(4, 4, w - 4, h - 4), 36, 36, border);

        Paint mono = new Paint(Paint.ANTI_ALIAS_FLAG);
        mono.setColor(Color.parseColor("#163328"));
        mono.setTypeface(Typeface.MONOSPACE);
        mono.setTextSize(28);
        c.drawText("COMMUNITY IMPACT • 2026", 64, 108, mono);

        Paint hero = new Paint(Paint.ANTI_ALIAS_FLAG);
        hero.setColor(Color.parseColor("#1A1C1B"));
        hero.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        hero.setTextSize(72);
        c.drawText(NumberFormat.getNumberInstance(Locale.US).format(totalActions) + " Actions", 64, 248, hero);

        Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
        body.setColor(Color.parseColor("#424844"));
        body.setTextSize(32);
        c.drawText(areaLabel + " citizens verified recycling & cleanup", 64, 332, body);
        c.drawText("actions across the CivicX network.", 64, 382, body);

        Paint divider = new Paint();
        divider.setColor(Color.parseColor("#C1C8C3"));
        c.drawLine(64, 468, w - 64, 468, divider);

        double tons = Math.max(0.5, totalActions * 0.00022);
        c.drawText(String.format(Locale.US, "%.1f Tons Diverted", tons), 64, 540, mono);
        c.drawText("CivicX Network", w - 300, 540, mono);
        return bmp;
    }

    private static void drawStat(Canvas c, String label, String value, float x, float y) {
        Paint lbl = new Paint(Paint.ANTI_ALIAS_FLAG);
        lbl.setColor(Color.parseColor("#D7F8E7"));
        lbl.setTextSize(26);
        c.drawText(label, x, y, lbl);

        Paint val = new Paint(Paint.ANTI_ALIAS_FLAG);
        val.setColor(Color.WHITE);
        val.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        val.setTextSize(46);
        c.drawText(value, x, y + 60, val);
    }

    public static Uri saveBitmapToPictures(Context context, Bitmap bmp, String fileName) throws Exception {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/CivicX");
            Uri uri = context.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (uri != null) {
                try (OutputStream out = context.getContentResolver().openOutputStream(uri)) {
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
                }
            }
            return uri;
        } else {
            File dir = new File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "CivicX");
            if (!dir.exists()) dir.mkdirs();
            File file = new File(dir, fileName);
            try (FileOutputStream fos = new FileOutputStream(file)) {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
            }
            return FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", file);
        }
    }

    public static void shareBitmap(Context context, Bitmap bmp, String caption) throws Exception {
        File cacheDir = new File(context.getCacheDir(), "images");
        if (!cacheDir.exists()) cacheDir.mkdirs();
        File file = new File(cacheDir, "civicx_share_" + System.currentTimeMillis() + ".png");
        try (FileOutputStream fos = new FileOutputStream(file)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
        Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", file);
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("image/png");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.putExtra(Intent.EXTRA_TEXT, caption);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        context.startActivity(Intent.createChooser(intent, "Share CivicX Post"));
    }
}
