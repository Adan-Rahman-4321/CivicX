package com.civicx.app.backend;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

/**
 * Generates crisp deterministic 21x21 QR-style matrix bitmaps for CivicBins,
 * Cleanup Event check-ins, and Reward Vouchers without external dependencies.
 */
public final class QrCodeGenerator {

    private QrCodeGenerator() {
    }

    public static Bitmap generateQrBitmap(String payload, int sizePx, int foregroundColor, int backgroundColor) {
        int grid = 21;
        boolean[][] matrix = new boolean[grid][grid];
        drawFinderPattern(matrix, 0, 0);
        drawFinderPattern(matrix, grid - 7, 0);
        drawFinderPattern(matrix, 0, grid - 7);

        long seed = 2166136261L;
        for (int i = 0; i < payload.length(); i++) {
            seed ^= payload.charAt(i);
            seed *= 16777619L;
        }

        for (int y = 0; y < grid; y++) {
            for (int x = 0; x < grid; x++) {
                if (isReserved(x, y, grid)) continue;
                seed ^= (x * 31L + y * 17L);
                seed = seed * 6364136223846793005L + 1442695040888963407L;
                matrix[y][x] = ((seed >>> 32) & 1L) == 1L;
            }
        }

        Bitmap bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(backgroundColor);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(foregroundColor);
        float margin = sizePx * 0.08f;
        float cell = (sizePx - 2 * margin) / grid;

        for (int y = 0; y < grid; y++) {
            for (int x = 0; x < grid; x++) {
                if (matrix[y][x]) {
                    float left = margin + x * cell;
                    float top = margin + y * cell;
                    canvas.drawRect(left, top, left + cell, top + cell, paint);
                }
            }
        }
        return bmp;
    }

    private static void drawFinderPattern(boolean[][] m, int startX, int startY) {
        for (int dy = 0; dy < 7; dy++) {
            for (int dx = 0; dx < 7; dx++) {
                boolean border = dx == 0 || dx == 6 || dy == 0 || dy == 6;
                boolean inner = dx >= 2 && dx <= 4 && dy >= 2 && dy <= 4;
                m[startY + dy][startX + dx] = border || inner;
            }
        }
    }

    private static boolean isReserved(int x, int y, int grid) {
        if (x < 8 && y < 8) return true;
        if (x >= grid - 8 && y < 8) return true;
        if (x < 8 && y >= grid - 8) return true;
        return x == 6 || y == 6;
    }
}
