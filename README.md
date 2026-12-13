# CivicX — Android Application (Assignments 2 & 3)

[![GitHub Repository](https://img.shields.io/badge/GitHub-Adan--Rahman--4321%2FCivicX-163328?style=flat&logo=github)](https://github.com/Adan-Rahman-4321/CivicX)

> 🔗 **Repository:** https://github.com/Adan-Rahman-4321/CivicX

**Course:** Android Application Development  
**Language:** Java + XML  
**Min SDK:** 26 (Android 8.0 Oreo)  
**Target SDK:** 36  
**Package:** `com.civicx.app`

---

## Assignment 3 — Adapters, Menus, Tabs & Navigation Drawer

Assignment 3 extends the existing app with four categories of features, all built on top of the Assignment 2 screens without changing any existing navigation or layout IDs.

### 1 — Custom Adapter + RecyclerView

| Class | Extends | Used In |
|---|---|---|
| `TransactionAdapter` | `RecyclerView.Adapter<TxViewHolder>` | `WalletFragment` — Transactions tab |
| `LbChallengesPagerAdapter` | `FragmentStateAdapter` (a `RecyclerView.Adapter` subclass) | `LeaderboardsChallengesActivity` |

`TransactionAdapter` binds `WalletTransaction` model objects from SQLite into `item_transaction_rv.xml` rows. Each row exposes a click listener (opens the voucher pass) and a long-click listener (triggers the Context Menu).

### 2 — Menus

| Menu Type | Where | Menu File | Trigger |
|---|---|---|---|
| **Options Menu** | `MainActivity` toolbar | `menu_main_options.xml` | Toolbar overflow (⋮) |
| **Context Menu** | `LeaderboardTabFragment` — leaderboard rows | `menu_leaderboard_context.xml` | Long-press a row |
| **Context Menu** | `WalletFragment` — transaction rows | `menu_transaction_context.xml` | Long-press a RecyclerView item |
| **Popup Menu** | `WalletFragment` — reward cards | `menu_reward_popup.xml` | Tap ⋮ on a reward card |

### 3 — Tab Navigation

`LeaderboardsChallengesActivity` now uses `TabLayout` + `ViewPager2` instead of a monolithic scroll view. The two tabs are:

- **Rankings** — `LeaderboardTabFragment` (leaderboard entries with period/scope filters, context menu)
- **Challenges** — `ChallengesTabFragment` (community challenge cards, join/submit actions)

Tabs are wired via `TabLayoutMediator`. The adapter is `LbChallengesPagerAdapter`.

### 4 — Navigation Drawer

`MainActivity` wraps its content in a `DrawerLayout` with a `NavigationView` on the left. The drawer is opened via the ☰ icon in the `Toolbar`. Menu items mirror the bottom navigation destinations and add shortcuts to Dashboard, Edit Profile, and Share Card. Sign-out is also available from the drawer.

### New Files (Assignment 3)

| File | Purpose |
|---|---|
| `ui/TransactionAdapter.java` | Custom `RecyclerView.Adapter` for wallet transactions |
| `ui/LbChallengesPagerAdapter.java` | `FragmentStateAdapter` for the two leaderboard/challenges tabs |
| `ui/LeaderboardTabFragment.java` | Rankings tab with period/scope chips and context menu |
| `ui/ChallengesTabFragment.java` | Community challenges tab |
| `res/layout/activity_leaderboards_challenges.xml` | Rewritten — `TabLayout` + `ViewPager2` |
| `res/layout/fragment_tab_leaderboard.xml` | Rankings tab layout |
| `res/layout/fragment_tab_challenges.xml` | Challenges tab layout |
| `res/layout/item_transaction_rv.xml` | RecyclerView row for a wallet transaction |
| `res/layout/layout_drawer_header.xml` | Navigation drawer header (avatar + name + email) |
| `res/menu/menu_drawer.xml` | Navigation drawer menu items |
| `res/menu/menu_main_options.xml` | Toolbar options menu |
| `res/menu/menu_leaderboard_context.xml` | Context menu for leaderboard rows |
| `res/menu/menu_transaction_context.xml` | Context menu for transaction rows |
| `res/menu/menu_reward_popup.xml` | Popup menu for reward cards |
| `res/drawable/ic_menu.xml` | Hamburger / drawer open icon |
| `res/drawable/ic_more_vert.xml` | Three-dot icon for reward card popup |

---

## Implemented Screens

| # | Screen | Activity / Fragment | Layout Type Used |
|---|--------|---------------------|-----------------|
| 1 | Splash / Onboarding | `SplashOnboardingActivity` | LinearLayout |
| 2 | Sign In | `SignInActivity` | LinearLayout |
| 3 | Register | `SignInActivity` (tab panel) | LinearLayout |
| 4 | Forgot Password | `ForgotPasswordActivity` | **ConstraintLayout** |
| 5 | Reset Password | `ResetPasswordActivity` | LinearLayout |
| 6 | Dashboard (Module Grid) | `DashboardActivity` | **GridLayout** |
| 7 | Home Feed | `HomeFragment` (in `MainActivity`) | LinearLayout |
| 8 | CivicMap | `MapFragment` (in `MainActivity`) | ConstraintLayout |
| 9 | Wallet & Rewards | `WalletFragment` (in `MainActivity`) | LinearLayout |
| 10 | Profile | `ProfileFragment` (in `MainActivity`) | LinearLayout |
| 11 | Trash Scanner | `TrashScannerActivity` | ConstraintLayout |
| 12 | Bin Verification | `BinVerificationActivity` | ConstraintLayout |
| 13 | Leaderboards & Challenges | `LeaderboardsChallengesActivity` | LinearLayout |
| 14 | Reward Voucher Pass | `RewardVoucherPassActivity` | ConstraintLayout |
| 15 | Edit Profile / Audit Log | `EditProfileActivity` | LinearLayout |
| 16 | Social Sharing Studio | `SocialSharingStudioActivity` | ConstraintLayout |
| 17 | Admin Console | `AdminConsoleActivity` | LinearLayout |
| 18 | Partner Portal | `PartnerPortalActivity` | LinearLayout |

---

## Navigation Flow

```
App Launch
    └── SplashOnboardingActivity  (3-step onboarding carousel)
            │  Already onboarded / session valid → skip directly to destination
            └── SignInActivity
                    ├── [Sign In tab]
                    │       ├── "Forgot password?" ──► ForgotPasswordActivity
                    │       │                               └── ResetPasswordActivity
                    │       │                                       └── SignInActivity (clear task)
                    │       └── Successful login
                    │               ├── CITIZEN role ──► MainActivity
                    │               │       ├── HomeFragment  (bottom nav: Home)
                    │               │       │       ├── [Scan button] ──► TrashScannerActivity
                    │               │       │       ├── [Verify Bin]  ──► BinVerificationActivity
                    │               │       │       └── [Challenges]  ──► LeaderboardsChallengesActivity
                    │               │       ├── MapFragment   (bottom nav: Map)
                    │               │       ├── TrashScannerActivity (bottom nav: Scan)
                    │               │       ├── WalletFragment (bottom nav: Wallet)
                    │               │       │       └── [Redeem] ──► RewardVoucherPassActivity
                    │               │       └── ProfileFragment (bottom nav: Profile)
                    │               │               ├── [Logout] ──► SignInActivity (clear task)
                    │               │               ├── [Edit Profile] ──► EditProfileActivity
                    │               │               ├── [Share Card]   ──► SocialSharingStudioActivity
                    │               │               ├── [Leaderboards] ──► LeaderboardsChallengesActivity
                    │               │               ├── [Admin Console]──► AdminConsoleActivity
                    │               │               └── [Partner Portal]─► PartnerPortalActivity
                    │               ├── ADMIN role  ──► AdminConsoleActivity
                    │               └── PARTNER role──► PartnerPortalActivity
                    └── [Create Account tab]
                            └── Successful registration ──► (same as login flow above)

DashboardActivity (accessible from sign-in flow as module overview)
    ├── [Scan Waste]    ──► TrashScannerActivity
    ├── [CivicMap]      ──► MainActivity (tab: Map)
    ├── [Wallet]        ──► MainActivity (tab: Wallet)
    ├── [Leaderboard]   ──► LeaderboardsChallengesActivity
    ├── [Profile]       ──► MainActivity (tab: Profile)
    ├── [Rewards]       ──► RewardVoucherPassActivity
    ├── [Challenges]    ──► LeaderboardsChallengesActivity
    ├── [Bin Verify]    ──► BinVerificationActivity
    └── [Open Home Feed]──► MainActivity
```

---

## Technical Requirements Coverage

### Layout Types
| Requirement | Where Demonstrated |
|---|---|
| `LinearLayout` | `activity_sign_in.xml`, `activity_reset_password.xml`, all fragment layouts |
| `GridLayout` | `activity_dashboard.xml` — 2-column module card grid |
| `ConstraintLayout` | `activity_forgot_password.xml`, `activity_bin_verification.xml`, `activity_trash_scanner.xml` |

### Input Controls
| Control | `inputType` | Used In |
|---|---|---|
| Email field | `textEmailAddress` | Sign In, Register, Forgot Password |
| Password field | `textPassword` | Sign In, Register, Reset Password |
| Name field | `textPersonName` | Register |
| Visible password toggle | runtime `InputType` swap | Sign In, Reset Password |

### Button Clicks & Validation
- **Sign In:** empty-field check → `repo.signIn()` → role-based routing
- **Register:** name/email non-empty + password ≥ 4 chars + passwords-match check → `repo.registerUser()`
- **Forgot Password:** non-empty + `Patterns.EMAIL_ADDRESS` regex → navigate to Reset Password
- **Reset Password:** length ≥ 6 + passwords-match → `repo.resetPassword()` → back to Sign In
- All errors set via `EditText.setError()` with focus

### Explicit Intents
Every screen transition uses `new Intent(context, TargetActivity.class)`. Post-login and post-logout transitions use `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK` to clear the back stack.

### Alternative Resources
| Resource folder | Purpose |
|---|---|
| `res/values/strings.xml` | ~70 externalized UI strings (labels, hints, errors, descriptions) |
| `res/values/colors.xml` | Light palette (Material3 color tokens) |
| `res/values-night/colors.xml` | Full dark-mode palette override |
| `res/values-night/themes.xml` | Dark-mode theme override |

### Authentication (Simulated / Local)
- User accounts stored in SQLite via `CivicXDatabaseHelper` (seed data included)
- Passwords stored as SHA-256 hashes via `JwtSessionManager.hashPassword()`
- Session token stored in `SharedPreferences` — validated on every app launch
- Password reset updates the hash directly in the local DB — no backend required
- Demo login buttons for Citizen / Admin / Partner roles for quick testing

---

## Project Structure

```
app/src/main/
├── java/com/civicx/app/
│   ├── CivicXApplication.java
│   ├── backend/
│   │   ├── CivicXDatabaseHelper.java   ← SQLite schema + seed data
│   │   ├── CivicXRepository.java       ← All data/business logic
│   │   ├── JwtSessionManager.java      ← Session + password hashing
│   │   ├── GeoUtils.java
│   │   ├── NotificationHelper.java
│   │   ├── QrCodeGenerator.java
│   │   ├── SocialCardRenderer.java
│   │   └── VerificationRewardEngine.java
│   ├── model/                          ← 16 plain-Java model classes
│   └── ui/
│       ├── SplashOnboardingActivity.java   ← LAUNCHER
│       ├── SignInActivity.java             ← Login + Register + inline recovery
│       ├── ForgotPasswordActivity.java     ← NEW — dedicated forgot-password screen
│       ├── ResetPasswordActivity.java      ← NEW — dedicated reset-password screen
│       ├── DashboardActivity.java          ← NEW — module grid overview
│       ├── MainActivity.java               ← Bottom-nav host (Citizen)
│       ├── HomeFragment.java
│       ├── MapFragment.java
│       ├── WalletFragment.java
│       ├── ProfileFragment.java
│       └── ...12 more activity files
└── res/
    ├── layout/          ← 20 screen layouts + 11 list-item layouts
    ├── drawable/        ← 61 vector drawables (icons + backgrounds)
    ├── values/          ← strings.xml, colors.xml, themes.xml, dimens.xml, styles.xml
    └── values-night/    ← colors.xml, themes.xml  (dark-mode overrides)
```

---

## How to Run

1. Open the project in **Android Studio**.
2. Sync Gradle (`File → Sync Project with Gradle Files`).
3. Run on a device or emulator with API 26+.
4. The app launches into the onboarding carousel on first run.
5. Tap **"Citizen"** / **"Admin"** / **"Partner"** demo buttons on the Sign In screen for instant access without creating an account.
