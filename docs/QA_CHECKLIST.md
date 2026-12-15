# GastosPH v1.0.0 — QA & Acceptance Criteria Audit (Spec §6)

Audit date: **2026-12-15**  
Release candidate: `com.gastosph.app` `versionCode = 1`, `versionName = "1.0.0"`

Status legend:
- **Verified (automated)** — Verified by passing JVM unit tests, static code/manifest audit, `lintDebug` (0 errors), and R8 `assembleRelease`.
- **Compiled, awaiting device run** — Instrumentation (`androidTest`) suite compiled cleanly into `app-debug-androidTest.apk`; requires an Android emulator or physical device (`.\gradlew.bat connectedDebugAndroidTest`) plus manual on-device verification.

---

## 1. Automated Verification Summary

| Check | Command / Artifact | Result |
|---|---|---|
| Debug APK build | `.\gradlew.bat assembleDebug` (`app-debug.apk`, 68.97 MB) | ✅ Passed (0 warnings) |
| Release APK build (R8 + resource shrinking) | `.\gradlew.bat assembleRelease` (`app-release-unsigned.apk`, 51.57 MB) | ✅ Passed (`lintVitalRelease` 0 errors) |
| JVM unit tests (22 test classes) | `.\gradlew.bat testDebugUnitTest` | ✅ **66/66 passed** (0 failed, 0 skipped) |
| Instrumentation & UI tests (12 test classes) | `.\gradlew.bat assembleDebugAndroidTest` (`app-debug-androidTest.apk`, 1.15 MB) | ✅ Compiled (awaiting emulator/device) |
| Android Lint | `.\gradlew.bat lintDebug` | ✅ Passed (**0 errors**) |
| Merged release manifest offline check | `release/.../AndroidManifest.xml` | ✅ **Zero `INTERNET` / `ACCESS_NETWORK_STATE`**; `allowBackup="false"` |
| Static security & architecture audit | `app/src/main/java/**/*.kt` | ✅ 0 `Log`/`println`, 0 cloud/network refs, 0 `Float`/`Double` in money/domain/data, 0 `fallbackToDestructiveMigration`, 0 `presentation → data.local` imports |

---

## 2. Spec §6 Acceptance Criteria Matrix

| # | Acceptance Criterion | Implementation & Automated Coverage | Device / Manual Verification Needed |
|---|---|---|---|
| 1 | App launches and completes first-time local setup | `OnboardingScreen`, `CompleteInitialSetupUseCase`, `AuthAndOnboardingUseCasesTest` (passed), `OnboardingAndLockUiTest` (compiled) | Launch on emulator/device and complete setup without network |
| 2 | Unlock via PIN and optional biometric when supported | `LockScreen`, `VerifyPinUseCase`, `BiometricAuthHelper`, `PinHasherTest` & `PinAttemptPolicyTest` (passed), `OnboardingAndLockUiTest` (compiled) | Test PIN unlock, wrong-PIN lockout, and fingerprint prompt on a biometric-capable device + device without biometrics |
| 3 | App lock policy *(updated by owner decision ID-009)* | Cold-start lock + manual **Lock now** (`SessionLockManager`, `MainActivity`, `SessionLockManagerTest` passed); 1-minute inactivity & background auto-lock removed per owner request | Verify cold-start PIN/biometric gate and manual **Lock now** in Settings |
| 4 | Multiple currency wallets displayed without invalid cross-currency aggregation | `WalletUseCases`, `ObserveDashboardSnapshotUseCase`, `DashboardScreen`, `WalletUseCasesTest` & `ObserveDashboardSnapshotUseCaseTest` (passed), `CoreFinanceUiTest` (compiled) | Create PHP and USD wallets and verify separate totals |
| 5 | Income & expenses created, edited, listed, filtered, and moved to trash/restored | `TransactionUseCases`, `TransactionsScreen`, `TransactionEditorScreen`, `TrashScreen`, `TransactionUseCasesTest` (passed), `GastosDatabaseTest` & `CoreFinanceUiTest` (compiled) | Create, edit, filter, trash, restore, and permanently delete a transaction |
| 6 | Financial calculations use exact monetary arithmetic | `Money` (`Long` minor units), `CurrencyCode`, `MoneyParser` (API 26+ exact `BigInteger` bounds), `MoneyFormatter`, `MoneyTest` (8/8 passed), static audit confirms zero `Float`/`Double` | — |
| 7 | Budgets support custom periods and calculate eligible expenses correctly | `BudgetUseCases`, `BudgetsScreen`, `BudgetUseCasesTest` (passed), `BudgetsAndSavingsUiTest` (compiled) | Create overlapping custom-date budgets and verify warning threshold |
| 8 | Savings goals accept manual contributions and preserve history | `SavingsGoalUseCases`, `SavingsScreen`, `SavingsGoalDetailScreen`, `SavingsGoalUseCasesTest` (passed), `BudgetsAndSavingsUiTest` (compiled) | Add manual contributions and verify wallet balance is unchanged |
| 9 | Recurring reminders require explicit confirmation before transaction creation | `RecurringUseCases`, `RecurrenceCalculator`, `RecurringReminderWorker`, `RecurringScreen`, `RecurringUseCasesTest` (passed), `ReportsAndRecurringUiTest` (compiled) | Test Confirm, +3 days postpone, and Skip on due occurrence |
| 10 | Receipt scanning works offline and supports the 6 approved extracted fields | `CameraXReceiptCapture`, bundled ML Kit `ReceiptTextRecognizer`, `ReceiptSemanticParser`, `ReceiptScannerScreen`, `ReceiptSemanticParserTest` (passed), `ReceiptReviewUiTest` (compiled) | Scan a printed receipt in Airplane Mode and edit fields before saving |
| 11 | One receipt creates one expense transaction regardless of item count | `SaveReviewedReceiptUseCase`, `ReceiptRepositoryImpl`, `SaveReviewedReceiptUseCaseTest` (passed), `GastosDatabaseTest` (compiled) | Save multi-item receipt and verify wallet deducts exactly once |
| 12 | Receipt images stored outside DB in private storage | `AppPrivateReceiptImageStorage` (`filesDir/receipts/`), `ReceiptEntity.imageRelativePath` (no BLOB), permanent-delete file cleanup | Verify image loads in Transaction Detail and is removed on permanent delete |
| 13 | Reports work offline for all required periods | `GenerateReportUseCase`, `ReportsScreen`, `ReportCharts`, `GenerateReportUseCaseTest` (passed), `ReportsAndRecurringUiTest` (compiled) | Switch Daily/Weekly/Monthly/Yearly/Custom in Airplane Mode |
| 14 | Encrypted backup export and restore work without internet | `BackupCryptoContainer` (PBKDF2-HMAC-SHA256 210k + AES-256-GCM AAD), `BackupArchiveCodec`, `BackupScreen`, `BackupCryptoContainerTest` (5/5 passed), `BackupArchiveAndValidatorTest` (3/3 passed) | Export `.gastosph` via SAF in Airplane Mode, modify data, then restore |
| 15 | Wrong password or corrupted backup rejected without changing current data | `BackupCryptoContainer`, `BackupValidator`, `BackupDao.replaceAllTablesAtomically`, `BackupCryptoContainerTest` & `BackupArchiveAndValidatorTest` (passed), `BackupRestoreDatabaseTest` & `BackupScreenUiTest` (compiled) | Attempt restore with wrong password & tampered file on device |
| 16 | Database migrations preserve existing records | Room schema exported (`app/schemas/.../1.json`), `DatabaseMigrations` (no destructive migration), `SchemaMigrationTest` (compiled) | Run `connectedDebugAndroidTest` to execute `SchemaMigrationTest` |
| 17 | Unit, database, and UI tests pass | 66/66 JVM unit tests passed; 12 `androidTest` suites compiled cleanly | Run `.\gradlew.bat connectedDebugAndroidTest` on emulator/device |
| 18 | README and technical documentation updated | `README.md`, `docs/PROGRESS.md`, `docs/DECISIONS.md`, `docs/QA_CHECKLIST.md` updated | — |
| 19 | No cloud account, Firebase, cloud DB, or automatic sync present | Verified via merged release manifest (zero `INTERNET`/`ACCESS_NETWORK_STATE`, `allowBackup="false"`) and static source audit | Verify full app flow in Airplane Mode |

---

## 3. On-Device QA Runbook (Run Before Distributing Signed Release)

1. Connect a physical Android device (API 26+) or start an Android Emulator in Android Studio (**Tools → Device Manager**).
2. Run all 12 instrumentation & Compose UI test suites:
   ```powershell
   $env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
   .\gradlew.bat connectedDebugAndroidTest
   ```
3. Enable **Airplane Mode** on the test device and walk through:
   - First-launch setup → PIN unlock → background lock → 60s inactivity lock.
   - Multi-currency wallets (PHP + USD) → income/expense CRUD → Trash & Restore.
   - Custom-period budget + Savings goal contribution.
   - CameraX receipt scan (grant & deny camera permission) + gallery fallback → edit items → save 1 transaction.
   - Recurring schedule → Confirm / Postpone / Skip + notification permission grant/deny.
   - Reports across all 5 periods.
   - Export encrypted `.gastosph` backup → wrong-password rejection → full atomic restore.
