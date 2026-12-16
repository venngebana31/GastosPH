# GastosPH — Personal Expense Tracker

A **fully offline, single-user, single-device** native Android app for tracking
personal income, expenses, wallets, budgets, savings goals, recurring reminders and
receipts. No account, no cloud, no Firebase, no sync: all data stays on the device.

The authoritative requirements, architecture and database design are in
[`Personal_Expense_Tracker_Engineering_Specification.md`](Personal_Expense_Tracker_Engineering_Specification.md).

- Progress log: [`docs/PROGRESS.md`](docs/PROGRESS.md)
- Decision register (open/resolved decisions): [`docs/DECISIONS.md`](docs/DECISIONS.md)
- QA & Acceptance Criteria audit: [`docs/QA_CHECKLIST.md`](docs/QA_CHECKLIST.md)

---

## Project facts

| Item | Value | a
|---|---|
| Application ID / package | `com.gastosph.app` |
| App name | GastosPH |
| minSdk / targetSdk / compileSdk | 26 / 36 / 37 |
| Language | Kotlin (AGP 9 built-in Kotlin support) |
| UI | Jetpack Compose + Material 3 |
| Persistence | Room 2.8.5 + SQLCipher 4.21.0 (encrypted at rest) + DataStore 1.3.0 |
| Architecture | MVVM + Clean Architecture principles |
| DI | Hilt (KSP) |
| Navigation | Navigation Compose (type-safe routes) |
| Build | Gradle Kotlin DSL + version catalog (`gradle/libs.versions.toml`) |

---

## Setup (beginner friendly)

### Requirements
- **Android Studio 2026.1.3** or newer (uses its bundled JDK, "JBR").
- Android SDK Platform **37** installed (Android Studio → *Tools → SDK Manager*).
- An emulator (*Tools → Device Manager*) or a physical device with USB debugging on.

### Open the project
1. Android Studio → **File → Open…** → choose the `GastosPH` folder.
2. Wait for **Gradle Sync** to finish (bottom status bar). The first sync downloads
   dependencies and needs internet once — the *app itself* never uses the network.
3. Select the `app` run configuration and a device, then press **Run ▶**.

### Command line (PowerShell, from the project folder)
```powershell
# Use Android Studio's bundled JDK
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"

.\gradlew.bat assembleDebug            # build the debug APK
.\gradlew.bat testDebugUnitTest        # run all 66 JVM unit tests
.\gradlew.bat lintDebug                # run Android Lint checks
.\gradlew.bat assembleDebugAndroidTest # compile all 12 instrumentation/UI test suites
.\gradlew.bat connectedDebugAndroidTest # run instrumentation/UI tests (needs emulator/device)
.\gradlew.bat assembleRelease          # build R8-minified release APK
```
Outputs:
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: `app/build/outputs/apk/release/app-release.apk` (when signed) or `app-release-unsigned.apk`

### Building a signed release APK (for installing on your phone)
Signing credentials are **never committed to Git** (`keystore.properties`, `*.jks`, and `*.keystore` are listed in `.gitignore`).

1. In Android Studio, open **Build → Generate Signed App Bundle / APK… → APK → Create new…** to generate a `.jks` keystore file (store it safely outside the repository and back up its password — future updates require the same signing key to preserve local data).
2. Or, to sign from the command line, create a local `keystore.properties` file in the project root:
   ```properties
   storeFile=C:/path/to/gastosph-release.jks
   storePassword=YOUR_STORE_PASSWORD
   keyAlias=gastosph
   keyPassword=YOUR_KEY_PASSWORD
   ```
3. Run `.\gradlew.bat assembleRelease` (or `.\gradlew.bat bundleRelease` for an `.aab`).
4. For future app updates, keep `applicationId = "com.gastosph.app"` and the same signing key, increment `versionCode` in `app/build.gradle.kts`, and add a tested Room migration in `DatabaseMigrations.kt`.

---

## Architecture

```
app/src/main/java/com/gastosph/app/
  GastosPhApp.kt            @HiltAndroidApp application
  MainActivity.kt           single activity, hosts Compose
  core/
    backup/                 portable .gastosph PBKDF2-HMAC-SHA256 + AES-256-GCM backup container
    common/                 dispatcher qualifiers, shared utilities, DI modules
    designsystem/           theme (colors, typography, shapes, spacing), icons, components
    files/                  private app-storage receipt image management
    money/                  exact integer minor-unit Money, ISO 4217 CurrencyCode, parser, formatter
    notifications/          offline WorkManager periodic reminders & privacy-safe local notification channels
    ocr/                    bundled offline ML Kit text recognition wrapper
    security/               Android Keystore AES-GCM cipher, DB key manager, PBKDF2 PIN hasher, lockout policy
    time/                   injectable ClockProvider, UTC epoch + ISO LocalDate strategy
    update/                 read-only GitHub Releases updater, semver comparator, SHA-256 verifier & APK installer
  data/
    backup/                 versioned backup manifest, ZIP archive codec, integrity validator, atomic restore repo
    datastore/              local profile preferences & non-plaintext security metadata
    local/                  Room v1 database (SQLCipher), 10 entities, 8 DAOs, converters, relations, default seeder
    mapper/ repository/     entity↔domain mappers and Hilt repository implementations
  domain/
    model/ repository/ usecase/   pure Kotlin business models, abstractions, and use cases
  presentation/
    navigation/             routes, top-level destinations, NavHost, root scaffold
    dashboard/ wallets/ categories/ transactions/ trash/   core finance MVVM screens
    budgets/ savings/       custom-period budgets and savings goals MVVM screens
    receipts/               CameraX offline receipt capture & editable OCR review UI
    reports/ recurring/     offline period reports with Compose charts & confirmation-required reminders
    onboarding/ authentication/ settings/   first-launch setup, PIN/biometric lock gate & Settings tab
```

Layer rules (spec §7.3):
- Presentation → Domain ← Data. Compose screens never touch Room DAOs.
- Room entities are mapped to domain models; ViewModels expose immutable `StateFlow`.
- Money is never `Float`/`Double` — integer minor units + ISO 4217 currency code.

### Privacy safeguards in place
- All financial data (Room + SQLCipher DB, wallets, transactions, receipts, PIN, backups)
  stays **100% offline and local-only** — nothing is ever uploaded or synced.
- `INTERNET` and `REQUEST_INSTALL_PACKAGES` are used **strictly** for read-only
  GitHub Releases update checks (`https://api.github.com/repos/venngebana31/GastosPH/releases/latest`)
  and downloading SHA-256-verified `.apk` updates into an isolated `FileProvider` cache folder.
- `allowBackup="false"` plus data-extraction rules exclude all data from Android
  Auto Backup / Google cloud backup and device-to-device transfer. Backups are
  manual, local, and password-encrypted (`.gastosph`).

---

## Publishing to GitHub & Automatic In-App Updates

This repository includes [`.github/workflows/release.yml`](.github/workflows/release.yml),
which automatically runs unit tests + Lint, builds a signed R8 release APK, computes
`sha256.txt`, and publishes a GitHub Release whenever you push a version tag (`v*`).

1. **Create a public repository** named `GastosPH` under your GitHub account (`venngebana31`).
   *(If you use a different username or repo name, update `GITHUB_OWNER` and `GITHUB_REPO` in `app/build.gradle.kts`.)*
2. **Add your signing keystore to GitHub Secrets (once)** — in your GitHub repo open
   **Settings → Secrets and variables → Actions → New repository secret** and add:
   - `RELEASE_KEYSTORE_BASE64` — Base64 string of your `.jks` file (`[Convert]::ToBase64String([IO.File]::ReadAllBytes("gastosph-release.jks")) | Set-Clipboard` in PowerShell)
   - `RELEASE_KEYSTORE_PASSWORD`
   - `RELEASE_KEY_ALIAS`
   - `RELEASE_KEY_PASSWORD`
3. **Publish a new update anytime:** commit your changes, push a new tag (for example `v1.0.1`), and GitHub Actions will build and publish the release automatically:
   ```powershell
   git tag v1.0.1
   git push origin v1.0.1
   ```
   The next time you open **GastosPH** (or tap **Settings → Check for updates**), an **Update now** button appears automatically to download, verify SHA-256, and install the new version while keeping all your local data intact.

---

## Dependencies (v1.0.0)
Defined in `gradle/libs.versions.toml`, verified 2026-12-15:
AGP 9.3.3, Gradle 9.9.4, Kotlin 2.4.21, KSP 2.3.15, Hilt 2.61, Compose BOM 2026.09.00,
Navigation Compose 2.10.2, Lifecycle 2.11.1, Activity Compose 1.13.0, Core KTX 1.19.1,
kotlinx-serialization 1.13.0, Coroutines 1.11.0, Room 2.8.5, SQLite KTX 2.7.1,
SQLCipher for Android 4.21.0, DataStore Preferences 1.3.0, CameraX 1.6.2, Bundled ML Kit
Text Recognition 16.0.1, WorkManager 2.11.2, Hilt Work 1.4.0, AndroidX Biometric 1.4.0.
Tests: JUnit 4.13.2, MockK 1.14.13, Turbine 1.2.1, Room Testing, AndroidX Test, Compose UI Test.

---

## Git workflow (Hybrid, spec §16.2)
- `main` — stable, tested releases only.
- `develop` — active development; small fixes committed directly.
- `feature/*` — major features, merged into `develop` via Pull Request.

Commit message style: `feat:`, `fix:`, `ui:`, `db:`, `test:`, `docs:`, `build:`.

---

## Development status
See [`docs/PROGRESS.md`](docs/PROGRESS.md) and [`docs/QA_CHECKLIST.md`](docs/QA_CHECKLIST.md).
All **11 implementation phases** are complete for **v1.0.0** (66/66 JVM unit tests passing,
`lintDebug` passing with 0 errors, R8 release APK built and verified offline). Run
`connectedDebugAndroidTest` and the manual Airplane Mode checklist in `docs/QA_CHECKLIST.md`
on an emulator or physical device before distributing a signed release APK.


-----CHANGE LOGS------
- [x] remove the autologout when not in use 

- [x] In transaction tab, remove the "+" icon on the button right   
- [x] In reports tab, remove the "Income vs Expenses" area as I don't need it, and also remove "Expenses by Category"  

- [x] In Dashboard, change the text format "Total Balance (PHP)" into "Total Balance" only
- [x] in Dashboard, remove the "GastosPH" and Date under it text
- [x] In Dashboard, remove the Add Transaction, Scan Receipt, Wallets, Categories, Savings, Recurring and Trash selection buttons
- [x] In Dashboard, add a button for "Add Transaction" and "Add Receipt" under the display Dashboard
