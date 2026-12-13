# CivicX — Android Application (Assignment 2)

**Course:** Android Application Development  
**Language:** Java + XML  
**Min SDK:** 26 (Android 8.0 Oreo)  
**Target SDK:** 36  
**Package:** `com.civicx.app`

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
