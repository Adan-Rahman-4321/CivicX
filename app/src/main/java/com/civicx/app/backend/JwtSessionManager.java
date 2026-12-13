package com.civicx.app.backend;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import androidx.appcompat.app.AppCompatDelegate;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Implements FR-1.3 (JWT-based authenticated session) and theme preference storage.
 */
public class JwtSessionManager {

    private static final String PREFS_NAME = "civicx_auth_prefs";
    private static final String KEY_JWT = "jwt_token";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_ONBOARDED = "onboarded";
    private static final String KEY_DARK_MODE = "dark_mode_pref"; // -1 system, 0 light, 1 dark
    private static final String HMAC_SECRET = "CivicX-2026-Tactile-Civic-Secret-Key";
    private static final long TOKEN_TTL_MS = 7L * 24L * 60L * 60L * 1000L;

    private final SharedPreferences prefs;

    public JwtSessionManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public String createJwt(long userId, String civicId, String role) {
        try {
            JSONObject header = new JSONObject();
            header.put("alg", "HS256");
            header.put("typ", "JWT");

            long now = System.currentTimeMillis();
            JSONObject payload = new JSONObject();
            payload.put("sub", String.valueOf(userId));
            payload.put("civic_id", civicId);
            payload.put("role", role);
            payload.put("iat", now);
            payload.put("exp", now + TOKEN_TTL_MS);

            String h64 = b64Url(header.toString().getBytes(StandardCharsets.UTF_8));
            String p64 = b64Url(payload.toString().getBytes(StandardCharsets.UTF_8));
            String signingInput = h64 + "." + p64;
            String sig = signHmac(signingInput);
            return signingInput + "." + sig;
        } catch (Exception e) {
            throw new IllegalStateException("JWT creation failed", e);
        }
    }

    public boolean verifyJwt(String token) {
        if (token == null || token.trim().isEmpty()) return false;
        String[] parts = token.split("\\.");
        if (parts.length != 3) return false;
        try {
            String expectedSig = signHmac(parts[0] + "." + parts[1]);
            if (!MessageDigest.isEqual(
                    expectedSig.getBytes(StandardCharsets.UTF_8),
                    parts[2].getBytes(StandardCharsets.UTF_8))) {
                return false;
            }
            byte[] decoded = Base64.decode(parts[1], Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
            JSONObject payload = new JSONObject(new String(decoded, StandardCharsets.UTF_8));
            long exp = payload.optLong("exp", 0L);
            return exp > System.currentTimeMillis();
        } catch (Exception e) {
            return false;
        }
    }

    public void saveSession(long userId, String civicId, String role) {
        String jwt = createJwt(userId, civicId, role);
        prefs.edit()
                .putLong(KEY_USER_ID, userId)
                .putString(KEY_JWT, jwt)
                .apply();
    }

    public boolean hasValidSession() {
        long userId = prefs.getLong(KEY_USER_ID, -1L);
        String jwt = prefs.getString(KEY_JWT, null);
        return userId > 0 && verifyJwt(jwt);
    }

    public long getCurrentUserId() {
        return prefs.getLong(KEY_USER_ID, -1L);
    }

    public String getJwtToken() {
        return prefs.getString(KEY_JWT, "");
    }

    public void clearSession() {
        prefs.edit().remove(KEY_USER_ID).remove(KEY_JWT).apply();
    }

    public void setOnboarded(boolean onboarded) {
        prefs.edit().putBoolean(KEY_ONBOARDED, onboarded).apply();
    }

    public boolean isOnboarded() {
        return prefs.getBoolean(KEY_ONBOARDED, false);
    }

    public void setThemeMode(int mode) {
        prefs.edit().putInt(KEY_DARK_MODE, mode).apply();
        applyThemeMode(mode);
    }

    public int getThemeMode() {
        return prefs.getInt(KEY_DARK_MODE, -1);
    }

    public void applySavedTheme() {
        applyThemeMode(getThemeMode());
    }

    public static void applyThemeMode(int mode) {
        if (mode == 0) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        } else if (mode == 1) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        }
    }

    public static String hashPassword(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(("CX_SALT:" + raw).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format(java.util.Locale.US, "%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return raw;
        }
    }

    private static String signHmac(String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(HMAC_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] sig = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        return b64Url(sig);
    }

    private static String b64Url(byte[] bytes) {
        return Base64.encodeToString(bytes, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
    }
}
