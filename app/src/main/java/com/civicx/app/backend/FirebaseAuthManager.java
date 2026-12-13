package com.civicx.app.backend;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;

import com.civicx.app.R;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

/**
 * Wrapper around Firebase Authentication.
 *
 * Supported operations
 * ─────────────────────
 * • Email + Password: register, sign-in
 * • Google Sign-In (OAuth2 via GoogleSignInClient)
 * • Password reset email (Firebase sendPasswordResetEmail)
 * • Sign-out
 * • Auth-state listener (session persistence across app restarts)
 *
 * Integration with the existing SQLite layer
 * ──────────────────────────────────────────
 * Firebase Auth is the AUTHENTICATION authority (identity & session token).
 * SQLite (via CivicXRepository) remains the AUTHORIZATION data store
 * (roles, wallet balances, challenges, etc.).
 *
 * On first login with a Firebase UID that doesn't exist in the local DB
 * the calling Activity is responsible for calling
 * {@code repo.createOrSyncFirebaseUser(firebaseUid, email, displayName)}
 * to create the local user record.
 */
public class FirebaseAuthManager {

    /** Request code for the Google Sign-In Intent. Pass to startActivityForResult(). */
    public static final int RC_GOOGLE_SIGN_IN = 9001;

    // ── Callback interfaces ───────────────────────────────────────────────────

    public interface AuthCallback {
        void onSuccess(FirebaseUser user);
        void onFailure(String errorMessage);
    }

    public interface VoidCallback {
        void onSuccess();
        void onFailure(String errorMessage);
    }

    // ── Fields ────────────────────────────────────────────────────────────────

    private static FirebaseAuthManager instance;

    private final FirebaseAuth firebaseAuth;
    private final GoogleSignInClient googleSignInClient;

    // ── Singleton constructor ─────────────────────────────────────────────────

    private FirebaseAuthManager(Context context) {
        firebaseAuth = FirebaseAuth.getInstance();

        // Build GoogleSignInOptions — the web client ID comes from google-services.json
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(context.getString(R.string.default_web_client_id))
                .requestEmail()
                .build();
        googleSignInClient = GoogleSignIn.getClient(context.getApplicationContext(), gso);
    }

    public static synchronized FirebaseAuthManager getInstance(Context context) {
        if (instance == null) {
            instance = new FirebaseAuthManager(context.getApplicationContext());
        }
        return instance;
    }

    // ── Current user ─────────────────────────────────────────────────────────

    /**
     * Returns the currently signed-in Firebase user, or null if no session exists.
     * Firebase Auth persists the session automatically across app restarts.
     */
    public FirebaseUser getCurrentUser() {
        return firebaseAuth.getCurrentUser();
    }

    /** True if a Firebase session is active (user is logged in). */
    public boolean isSignedIn() {
        return firebaseAuth.getCurrentUser() != null;
    }

    // ── Email + Password ──────────────────────────────────────────────────────

    /**
     * Register a new account with email and password.
     * On success the Firebase user is returned via {@code callback.onSuccess()}.
     */
    public void registerWithEmail(String email, String password, @NonNull AuthCallback callback) {
        firebaseAuth.createUserWithEmailAndPassword(email.trim(), password)
                .addOnSuccessListener(result -> callback.onSuccess(result.getUser()))
                .addOnFailureListener(e -> callback.onFailure(friendlyError(e.getMessage())));
    }

    /**
     * Sign in with email and password.
     */
    public void signInWithEmail(String email, String password, @NonNull AuthCallback callback) {
        firebaseAuth.signInWithEmailAndPassword(email.trim(), password)
                .addOnSuccessListener(result -> callback.onSuccess(result.getUser()))
                .addOnFailureListener(e -> callback.onFailure(friendlyError(e.getMessage())));
    }

    // ── Password Reset ────────────────────────────────────────────────────────

    /**
     * Send a password-reset email via Firebase.
     * The user clicks the link in the email and sets a new password on the
     * Firebase-hosted reset page — no custom ResetPasswordActivity needed for
     * the Firebase flow (ResetPasswordActivity still works for the local SQLite flow).
     */
    public void sendPasswordResetEmail(String email, @NonNull VoidCallback callback) {
        firebaseAuth.sendPasswordResetEmail(email.trim())
                .addOnSuccessListener(unused -> callback.onSuccess())
                .addOnFailureListener(e -> callback.onFailure(friendlyError(e.getMessage())));
    }

    // ── Google Sign-In ────────────────────────────────────────────────────────

    /**
     * Returns the Intent to launch Google's account-picker UI.
     * Call {@code startActivityForResult(intent, RC_GOOGLE_SIGN_IN)} in your Activity.
     */
    public Intent getGoogleSignInIntent() {
        return googleSignInClient.getSignInIntent();
    }

    /**
     * Call this inside {@code onActivityResult()} when requestCode == RC_GOOGLE_SIGN_IN.
     * Exchanges the Google ID token for a Firebase credential and signs in.
     */
    public void handleGoogleSignInResult(Intent data, @NonNull AuthCallback callback) {
        Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(data);
        try {
            GoogleSignInAccount account = task.getResult(ApiException.class);
            firebaseCredentialSignIn(
                    GoogleAuthProvider.getCredential(account.getIdToken(), null),
                    callback);
        } catch (ApiException e) {
            callback.onFailure("Google Sign-In cancelled or failed: " + e.getStatusCode());
        }
    }

    private void firebaseCredentialSignIn(AuthCredential credential, AuthCallback callback) {
        firebaseAuth.signInWithCredential(credential)
                .addOnSuccessListener(result -> callback.onSuccess(result.getUser()))
                .addOnFailureListener(e -> callback.onFailure(friendlyError(e.getMessage())));
    }

    // ── Sign-Out ──────────────────────────────────────────────────────────────

    /**
     * Signs out from both Firebase Auth and Google (revokes the Google token so
     * the account picker shows again on the next Google Sign-In).
     */
    public void signOut(Activity activity) {
        firebaseAuth.signOut();
        googleSignInClient.signOut();
    }

    // ── Auth-State Listener ───────────────────────────────────────────────────

    /**
     * Add a listener that fires whenever the auth state changes (sign-in / sign-out).
     * Remember to remove it in {@code onStop()} to avoid memory leaks.
     */
    public void addAuthStateListener(FirebaseAuth.AuthStateListener listener) {
        firebaseAuth.addAuthStateListener(listener);
    }

    public void removeAuthStateListener(FirebaseAuth.AuthStateListener listener) {
        firebaseAuth.removeAuthStateListener(listener);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * Converts Firebase's verbose error messages into short user-facing strings.
     */
    private static String friendlyError(String raw) {
        if (raw == null) return "An unknown error occurred.";
        if (raw.contains("email address is already in use"))
            return "An account already exists with this email.";
        if (raw.contains("badly formatted"))
            return "Please enter a valid email address.";
        if (raw.contains("password is invalid") || raw.contains("no user record"))
            return "Incorrect email or password.";
        if (raw.contains("at least 6 characters"))
            return "Password must be at least 6 characters.";
        if (raw.contains("network error") || raw.contains("NETWORK_ERROR"))
            return "No internet connection. Please try again.";
        if (raw.contains("too many requests") || raw.contains("TOO_MANY_ATTEMPTS"))
            return "Too many failed attempts. Please try again later.";
        return raw;
    }
}
