package com.civicx.app.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;

import com.civicx.app.R;
import com.civicx.app.backend.CivicXRepository;
import com.civicx.app.backend.FirebaseAuthManager;
import com.civicx.app.model.User;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.navigation.NavigationView;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * Main activity — Assignment 3 additions on top of Assignment 2:
 *
 *  ✅ Navigation Drawer  — DrawerLayout + NavigationView + ActionBarDrawerToggle
 *  ✅ Options Menu       — onCreateOptionsMenu / onOptionsItemSelected
 *  ✅ Toolbar            — setSupportActionBar; hamburger icon opens drawer
 *
 * All Assignment 2 behaviour (BottomNavigation, Fragment swapping) is unchanged.
 */
public class MainActivity extends AppCompatActivity
        implements NavigationView.OnNavigationItemSelectedListener {

    // ── Views ────────────────────────────────────────────────────────────────
    private DrawerLayout         drawerLayout;
    private NavigationView       navView;
    private BottomNavigationView bottomNav;
    private Toolbar              toolbar;

    // ── Data ─────────────────────────────────────────────────────────────────
    private CivicXRepository repo;

    // ════════════════════════════════════════════════════════════════════════
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        repo = new CivicXRepository(this);

        // ── Toolbar (replaces default ActionBar) ─────────────────────────────
        toolbar = findViewById(R.id.main_toolbar);
        setSupportActionBar(toolbar);

        // ── Navigation Drawer ────────────────────────────────────────────────
        drawerLayout = findViewById(R.id.drawer_layout);
        navView      = findViewById(R.id.nav_view);

        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(
                this, drawerLayout, toolbar,
                R.string.drawer_open, R.string.drawer_close);
        drawerLayout.addDrawerListener(toggle);
        toggle.syncState();

        navView.setNavigationItemSelectedListener(this);

        // Populate drawer header with live user data
        bindDrawerHeader();

        // ── Bottom Navigation (unchanged from Assignment 2) ───────────────────
        bottomNav = findViewById(R.id.bottom_navigation);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_scan) {
                startActivity(new Intent(this, TrashScannerActivity.class));
                return false;
            }
            Fragment f;
            if      (id == R.id.nav_home)    f = new HomeFragment();
            else if (id == R.id.nav_map)     f = new MapFragment();
            else if (id == R.id.nav_wallet)  f = new WalletFragment();
            else if (id == R.id.nav_profile) f = new ProfileFragment();
            else return false;

            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, f)
                    .commit();
            return true;
        });

        int initialTab = getIntent().getIntExtra("tab_id", R.id.nav_home);
        if (savedInstanceState == null) {
            bottomNav.setSelectedItemId(initialTab);
        }

        requestRuntimePermissionsIfNeeded();
    }

    // ════════════════════════════════════════════════════════════════════════
    // Options Menu (⋮ overflow)
    // ════════════════════════════════════════════════════════════════════════

    /**
     * Inflates menu_main_options.xml into the toolbar.
     * Satisfies the "Options Menu with app-level actions" requirement.
     */
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main_options, menu);
        return true;
    }

    /**
     * Handles every options-menu item click.
     */
    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.opt_dashboard) {
            startActivity(new Intent(this, DashboardActivity.class));
            return true;
        }
        if (id == R.id.opt_leaderboard) {
            startActivity(new Intent(this, LeaderboardsChallengesActivity.class));
            return true;
        }
        if (id == R.id.opt_scan) {
            startActivity(new Intent(this, TrashScannerActivity.class));
            return true;
        }
        if (id == R.id.opt_edit_profile) {
            startActivity(new Intent(this, EditProfileActivity.class));
            return true;
        }
        if (id == R.id.opt_share_card) {
            startActivity(new Intent(this, SocialSharingStudioActivity.class));
            return true;
        }
        if (id == R.id.opt_sign_out) {
            signOut();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    // ════════════════════════════════════════════════════════════════════════
    // Navigation Drawer item selection
    // ════════════════════════════════════════════════════════════════════════

    /**
     * Handles every drawer menu item click.
     * Satisfies the "Navigation Drawer to access different modules" requirement.
     */
    @Override
    public boolean onNavigationItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();

        if      (id == R.id.drawer_home)        navigateToTab(R.id.nav_home);
        else if (id == R.id.drawer_map)         navigateToTab(R.id.nav_map);
        else if (id == R.id.drawer_wallet)      navigateToTab(R.id.nav_wallet);
        else if (id == R.id.drawer_scan)        startActivity(new Intent(this, TrashScannerActivity.class));
        else if (id == R.id.drawer_profile)     navigateToTab(R.id.nav_profile);
        else if (id == R.id.drawer_leaderboard) startActivity(new Intent(this, LeaderboardsChallengesActivity.class));
        else if (id == R.id.drawer_dashboard)   startActivity(new Intent(this, DashboardActivity.class));
        else if (id == R.id.drawer_edit_profile)startActivity(new Intent(this, EditProfileActivity.class));
        else if (id == R.id.drawer_share)       startActivity(new Intent(this, SocialSharingStudioActivity.class));
        else if (id == R.id.drawer_logout)      signOut();

        drawerLayout.closeDrawer(GravityCompat.START);
        return true;
    }

    // ════════════════════════════════════════════════════════════════════════
    // Public helpers (called by child Fragments)
    // ════════════════════════════════════════════════════════════════════════

    public void navigateToTab(int menuItemId) {
        if (bottomNav != null) bottomNav.setSelectedItemId(menuItemId);
    }

    // ════════════════════════════════════════════════════════════════════════
    // Back press — close drawer first if open
    // ════════════════════════════════════════════════════════════════════════

    @Override
    public void onBackPressed() {
        if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        } else {
            super.onBackPressed();
        }
    }

    // ════════════════════════════════════════════════════════════════════════
    // Deep-link tab from new Intent (unchanged from Assignment 2)
    // ════════════════════════════════════════════════════════════════════════

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        int tabId = intent.getIntExtra("tab_id", -1);
        if (tabId > 0 && bottomNav != null) {
            bottomNav.setSelectedItemId(tabId);
        }
    }

    // ════════════════════════════════════════════════════════════════════════
    // Private helpers
    // ════════════════════════════════════════════════════════════════════════

    /** Populates the NavigationView header with live user data from SQLite. */
    private void bindDrawerHeader() {
        View header = navView.getHeaderView(0);
        if (header == null) return;

        User user = repo.getCurrentUser();
        if (user == null) return;

        TextView tvInitials = header.findViewById(R.id.tv_drawer_initials);
        TextView tvName     = header.findViewById(R.id.tv_drawer_name);
        TextView tvCivicId  = header.findViewById(R.id.tv_drawer_civic_id);
        TextView tvTier     = header.findViewById(R.id.tv_drawer_tier);
        TextView tvBalance  = header.findViewById(R.id.tv_drawer_balance);

        // Build initials from first + last name
        String[] parts    = user.fullName.trim().split("\\s+");
        String   initials = parts.length >= 2
                ? String.valueOf(parts[0].charAt(0)) + parts[parts.length - 1].charAt(0)
                : user.fullName.substring(0, Math.min(2, user.fullName.length()));
        tvInitials.setText(initials.toUpperCase(Locale.US));

        tvName.setText(user.fullName);
        tvCivicId.setText(user.civicId);
        tvTier.setText(user.tier + " Tier");
        tvBalance.setText(NumberFormat.getNumberInstance(Locale.US)
                .format(user.walletBalance) + " CivicCoins");
    }

    private void signOut() {
        // Sign out from Firebase Auth (clears Firebase session + Google token)
        FirebaseAuthManager.getInstance(this).signOut(this);
        // Also clear the local JWT session
        repo.getSessionManager().clearSession();
        Intent intent = new Intent(this, SignInActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    private void requestRuntimePermissionsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS,
                                Manifest.permission.ACCESS_FINE_LOCATION}, 101);
            }
        }
    }
}
