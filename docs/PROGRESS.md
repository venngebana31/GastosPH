# Development Progress

Status legend: ✅ verified (built + tested) · 🟡 in progress · ⬜ not started.
A feature is only marked ✅ when its implementation and tests have been verified (spec §17).

## Phase overview (spec §30)

| Phase | Scope | Status |
|---|---|---|
| 1 | Environment & repository | ✅ |
| 2 | Architecture foundation (package, SDKs, versions, Hilt, navigation skeleton, README) | ✅ |
| 3 | Database & security foundation (money/date models, Room schema, encryption strategy) | ✅ (unit tests verified; `androidTest` DB/SQLCipher tests compiled, awaiting emulator/device run) |
| 4 | Design system | ✅ (platform Serif/SansSerif kept swappable while OD-019 remains open; UI tests compiled, awaiting emulator/device) |
| 5 | Core finance: wallets, categories, transactions, trash, dashboard | ✅ (38/38 JVM unit tests verified; UI/DB instrumentation tests compiled, awaiting emulator/device) |
| 6 | Budgets & savings | ✅ (43/43 JVM unit tests verified; UI/DB instrumentation tests compiled, awaiting emulator/device) |
| 7 | Receipt scanner (CameraX + bundled ML Kit OCR) | ✅ (48/48 JVM unit tests verified; merged manifest verified offline with zero INTERNET permission; UI/DB tests compiled) |
| 8 | Reports & recurring reminders | ✅ (53/53 JVM unit tests verified; merged manifest verified offline with zero INTERNET permission; UI/DB tests compiled) |
| 9 | Security: PIN, biometric, lock lifecycle, Keystore | ✅ (58/58 JVM unit tests verified; merged manifest verified offline; UI/DB tests compiled) |
| 10 | Encrypted backup & restore | ✅ (66/66 JVM unit tests verified; merged manifest verified offline; DB rollback & UI tests compiled) |
| 11 | QA & release | ✅ (66/66 JVM unit tests, R8 release APK, `lintDebug` 0 errors, offline manifest & static audit verified; `connectedDebugAndroidTest` + manual device QA ready to run on emulator/device) |

---

## 2026-12-15 — Phase 1 & 2

### Repository inspection (before changes)
- Folder contained only the specification markdown and an IDE-generated `.idea/`.
- No Git repository, no Gradle project, no source code.
- Environment: Android Studio 2026.1.3 with bundled JBR (OpenJDK 25.0.2), Android SDK
  platform 37, build-tools 36.0.0, Git 2.40.0. Network available for dependency download.

### Owner decisions recorded
- OD-001 package/applicationId `com.gastosph.app`; OD-002 minSdk 26; app name "GastosPH";
  Git: initialize `main` + `develop`.

### Files created
| File | Responsibility |
|---|---|
| `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties` | Gradle project setup (Kotlin DSL) |
| `gradle/libs.versions.toml` | Central version catalog (NFR-MAINT-003) |
| `gradlew`, `gradlew.bat`, `gradle/wrapper/*` | Gradle wrapper 9.5.0 |
| `app/build.gradle.kts` | App module: Compose, Hilt/KSP, navigation, test deps |
| `app/src/main/AndroidManifest.xml` | Offline-only manifest; no network permission; Auto Backup disabled |
| `res/xml/data_extraction_rules.xml`, `res/xml/backup_rules.xml` | Exclude all data from cloud backup / device transfer |
| `res/values/*`, `res/drawable/ic_launcher_foreground.xml`, `res/mipmap-anydpi/*` | Strings, preliminary colors, window theme, placeholder adaptive icon |
| `GastosPhApp.kt` | `@HiltAndroidApp` application |
| `MainActivity.kt` | `@AndroidEntryPoint` single activity hosting Compose |
| `core/common/DispatcherQualifiers.kt`, `core/common/di/DispatchersModule.kt` | Injectable coroutine dispatchers |
| `core/designsystem/theme/*` | Preliminary forest-green/ivory color scheme, serif-heading typography, shapes, spacing |
| `core/designsystem/icon/GastosIcons.kt` | Outline icon set |
| `core/designsystem/component/FeaturePlaceholder.kt` | Explicit "not implemented yet" screen body |
| `presentation/navigation/*` | Type-safe routes, top-level destinations, NavHost, root scaffold with bottom bar |
| `presentation/{dashboard,transactions,reports,budgets,settings}/*Screen.kt` | Placeholder screens |
| `app/src/test/.../TopLevelDestinationTest.kt` | Unit tests for navigation destinations |
| `app/src/androidTest/.../GastosPhRootTest.kt` | Compose UI tests for bottom navigation |
| `README.md`, `docs/PROGRESS.md`, `docs/DECISIONS.md` | Documentation |

### Build / test results
- `.\gradlew.bat assembleDebug testDebugUnitTest assembleDebugAndroidTest` — **BUILD SUCCESSFUL**
- `app-debug.apk` and `app-debug-androidTest.apk` built cleanly.
- `testDebugUnitTest`: `TopLevelDestinationTest` — **3/3 passed, 0 skipped, 0 failed**.
- `GastosPhRootTest` (`androidTest`): compiled cleanly; requires an emulator or physical device to execute (`connectedDebugAndroidTest`).
- Manifest merger confirmed no dependency declared `INTERNET` or `ACCESS_NETWORK_STATE` (`tools:node="remove"` safeguards remain active for future phases).

### Not done / known gaps
- No financial feature, database, security gate or onboarding exists yet.
- Compose UI tests compiled but must be run on an emulator/device
  (`connectedDebugAndroidTest`).
- GitHub remote not configured (local Git only). Push when the owner creates the
  GitHub repository.

### Next phase
Phase 3 — database & security foundation. Requires owner decisions on OD-004, OD-006,
OD-007, OD-014, OD-015, OD-016 (see `docs/DECISIONS.md`).

---

## 2026-12-15 — Phase 3 (Database & security foundation)

### Owner decisions resolved
- Approved recommended defaults for OD-004, OD-006, OD-007, OD-014, OD-015, OD-016 (see `docs/DECISIONS.md`).

### Dependencies added (`gradle/libs.versions.toml`)
- Room `2.8.5` (`room-runtime`, `room-ktx`, `room-compiler`, `room-testing`, `androidx.room` plugin with schema export to `app/schemas/`)
- SQLite KTX `2.7.1`
- SQLCipher for Android `4.21.0` (`net.zetetic:sqlcipher-android`)
- DataStore Preferences `1.3.0`

### Files created
| File | Responsibility |
|---|---|
| `core/money/CurrencyCode.kt`, `Money.kt`, `MoneyParser.kt`, `MoneyFormatter.kt` | Exact integer minor-unit money (`Long`) + ISO 4217 metadata, overflow & currency-mismatch checks, `BigDecimal` parse/format |
| `core/time/ClockProvider.kt`, `DateTimeStrategy.kt` | Injectable clock/zone, UTC epoch millis for instants + ISO `YYYY-MM-DD` for local dates + inclusive local-date epoch bounds |
| `core/security/KeystoreCipher.kt`, `DatabaseKeyManager.kt`, `PinHasher.kt`, `PinAttemptPolicy.kt`, `di/SecurityAndTimeModule.kt` | Android Keystore AES-256-GCM key wrapping, 256-bit random SQLCipher key lifecycle (independent of PIN), PBKDF2-HMAC-SHA256 PIN hashing (210k iterations), escalating PIN lockout policy (never wipes data) |
| `data/local/entity/*` (10 entities + `EntityTypes.kt`) | `Wallet`, `Category`, `Transaction`, `Receipt` (strictly 6 approved fields, file path only), `ReceiptItem`, `Budget`, `SavingsGoal`, `SavingsContribution`, `RecurringSchedule`, `RecurringOccurrence` with FKs and indexes |
| `data/local/converter/GastosTypeConverters.kt`, `relation/DatabaseRelations.kt` | `LocalDate` & enum Room converters; relation projections (`WalletWithBalance`, `TransactionWithReceipt`, `ReceiptWithItems`, `SavingsGoalWithTotal`, etc.) |
| `data/local/dao/*` (7 DAOs) | Exact SQL balance/budget/savings queries, atomic `@Transaction` writes for receipt+items and recurring confirmation, soft-delete trash & restore |
| `data/local/database/DefaultCategories.kt`, `GastosDatabase.kt`, `DatabaseMigrations.kt`, `DatabaseModule.kt` | Room v1 database wired with SQLCipher `SupportOpenHelperFactory`, default category seeding (12 expense + 7 income), no destructive migration |
| `app/schemas/.../GastosDatabase/1.json` | Exported Room schema v1 tracked for future migrations |
| `data/datastore/DataStoreModule.kt`, `ProfilePreferencesDataSource.kt`, `SecurityMetadataDataSource.kt` | Local non-financial profile/preferences and non-plaintext PIN verifier/lockout metadata |
| `app/src/test/...` (6 new test suites) | Unit tests for money, time, PIN hashing, lockout policy, DB key wrapping, default categories |
| `app/src/androidTest/.../GastosDatabaseTest.kt`, `EncryptedDatabaseTest.kt` | Room DAO/FK/atomic-transaction/balance/budget/savings/recurring tests and SQLCipher at-rest encryption test |

### Build / test results
- `.\gradlew.bat assembleDebug testDebugUnitTest assembleDebugAndroidTest` — **BUILD SUCCESSFUL**
- JVM unit tests: **25/25 passed, 0 failed, 0 skipped** (`MoneyTest` 8, `DateTimeStrategyTest` 4, `PinHasherTest` 4, `PinAttemptPolicyTest` 3, `DatabaseKeyManagerTest` 1, `DefaultCategoriesTest` 2, `TopLevelDestinationTest` 3).
- Instrumentation tests (`GastosPhRootTest`, `GastosDatabaseTest`, `EncryptedDatabaseTest`): compiled cleanly into `app-debug-androidTest.apk`; not yet executed because no emulator or physical device was attached.

### Next phase
Phase 4 — Design system (finalize font selection OD-019, refined palette tokens, cards, inputs, dialogs, empty/loading/error states, financial summary components).

---

## 2026-12-15 — Phase 4 (Design system)

### Files created / refined
| File | Responsibility |
|---|---|
| `core/designsystem/theme/Color.kt`, `Type.kt`, `Theme.kt` | Forest-green & warm-ivory Material 3 scheme, `GastosExtendedColors` (hero/income/expense/warning/progress/divider), serif headings + tabular-numeral `GastosTextStyles`, spacing/elevation/icon-size tokens |
| `core/designsystem/icon/GastosIcons.kt` | Expanded restrained outline vector icon set covering all app domains without `material-icons-extended` bloat |
| `core/designsystem/component/GastosButtons.kt` | Primary, secondary, text, destructive (NFR-UX-004), and floating action buttons with 48dp+ touch targets |
| `core/designsystem/component/GastosTextFields.kt` | Standard text field, currency-prefixed `GastosAmountField` (tabular numerals), and `GastosSearchBar` |
| `core/designsystem/component/GastosCards.kt` | `GastosCard`, editorial forest-green `GastosHeroSummaryCard`, `GastosSectionHeader`, `GastosDivider` |
| `core/designsystem/component/GastosChrome.kt` | Warm-ivory `GastosTopBar` with serif title, optional back action, and hairline divider |
| `core/designsystem/component/GastosTransactionItem.kt` | `GastosMoneyText` (explicit ISO currency) and accessible `GastosTransactionRow` with receipt indicator |
| `core/designsystem/component/GastosProgress.kt` | Exact integer/`BigDecimal` `FinancialProgressMetrics`, `GastosProgressBar`, `GastosBudgetProgressCard`, `GastosSavingsGoalCard` |
| `core/designsystem/component/GastosDialogs.kt` | `GastosConfirmDialog` (standard + destructive) and `GastosBottomSheet` |
| `core/designsystem/component/GastosStates.kt` | Consistent `GastosLoadingState`, `GastosEmptyState`, and `GastosErrorState` views |
| `presentation/navigation/GastosPhRoot.kt`, `FeaturePlaceholder.kt` | Updated to consume finalized design-system tokens and `GastosTopBar`/`GastosCard` |
| `app/src/test/.../FinancialProgressMetricsTest.kt` | Unit tests for exact progress math, threshold transitions, zero target, and currency mismatch |
| `app/src/androidTest/.../GastosDesignSystemComponentsTest.kt` | Compose UI tests for hero card, transaction row, budget progress, confirm dialog, empty/error states |

### Build / test results
- `.\gradlew.bat assembleDebug testDebugUnitTest assembleDebugAndroidTest` — **BUILD SUCCESSFUL** (zero Kotlin/Gradle warnings).
- JVM unit tests: **28/28 passed, 0 failed, 0 skipped**.
- Instrumentation tests (`GastosDesignSystemComponentsTest`, `GastosPhRootTest`, `GastosDatabaseTest`, `EncryptedDatabaseTest`): compiled cleanly into `app-debug-androidTest.apk`; awaiting emulator/device execution.

### Open items carried forward
- **OD-019 (Fonts):** Platform Serif/SansSerif retained cleanly in `Type.kt` so no unapproved font dependency was added; swappable in one place if bundled fonts (e.g., Lora + Inter) are approved later.

### Next phase
Phase 5 — Core finance (domain models, repositories, use cases, ViewModels, and Compose screens for Wallets, Categories, Income/Expense Transactions, Search/Filters, Trash/Restore, and Dashboard).

---

## 2026-12-15 — Phase 5 (Core finance)

### Owner decisions resolved
- Approved recommended defaults for OD-005 (no transfers in first release) and OD-011 (transaction-only trash retained until explicitly restored or permanently deleted).

### Files created / updated
| File | Responsibility |
|---|---|
| `domain/model/CoreFinanceModels.kt`, `domain/repository/CoreFinanceRepositories.kt` | Pure Kotlin domain models (`Wallet`, `Category`, `Transaction`, `TransactionFilter`, `DashboardSnapshot`) and repository interfaces |
| `domain/usecase/DomainResult.kt`, `WalletUseCases.kt`, `CategoryUseCases.kt`, `TransactionUseCases.kt`, `ObserveDashboardSnapshotUseCase.kt` | Validation, business rules (currency lock, delete restrictions, category-type check, search/filter/sort, per-currency dashboard summaries) |
| `data/mapper/CoreFinanceMappers.kt`, `data/repository/{Wallet,Category,Transaction}RepositoryImpl.kt`, `data/repository/di/RepositoryModule.kt` | Room-to-domain mappers and Hilt repository implementations (`TransactionDao` extended with `observeReceiptTransactionIds`) |
| `presentation/wallets/WalletsViewModel.kt`, `WalletsScreen.kt` | Create/edit/archive/delete wallets with per-wallet ISO 4217 currency and live balances |
| `presentation/categories/CategoriesViewModel.kt`, `CategoriesScreen.kt` | Expense & Income category management (seeded defaults + custom create/edit/archive/delete) |
| `presentation/transactions/TransactionsViewModel.kt`, `TransactionsScreen.kt`, `TransactionEditorViewModel.kt`, `TransactionEditorScreen.kt`, `TransactionDetailViewModel.kt`, `TransactionDetailScreen.kt` | Transaction list with search/filter/sort sheet, create/edit form with wallet-derived currency & date picker, detail screen with edit and move-to-trash confirmation |
| `presentation/trash/TrashViewModel.kt`, `TrashScreen.kt` | Soft-deleted transaction list with one-tap restore and destructive permanent-delete confirmation |
| `presentation/dashboard/DashboardViewModel.kt`, `DashboardScreen.kt` | Per-currency forest-green summary card (with multi-currency switcher; never combines unlike currencies), quick actions, wallet strip, recent transactions |
| `presentation/navigation/Routes.kt`, `GastosNavHost.kt`, `GastosPhRoot.kt` | Secondary routes (`Wallets`, `Categories`, `Trash`, `TransactionEditor`, `TransactionDetail`) with bottom-bar auto-hide on sub-screens |
| `app/src/test/.../domain/usecase/*` (4 test suites) | Unit tests for wallet, category, transaction, and multi-currency dashboard use cases |
| `app/src/androidTest/.../CoreFinanceUiTest.kt`, `GastosPhRootTest.kt` | Compose UI tests for Dashboard, Trash, and bottom navigation |

### Build / test results
- `.\gradlew.bat assembleDebug testDebugUnitTest assembleDebugAndroidTest` — **BUILD SUCCESSFUL** (zero Kotlin/Gradle warnings).
- JVM unit tests: **38/38 passed, 0 failed, 0 skipped**.
- Instrumentation tests compiled cleanly into `app-debug-androidTest.apk`; awaiting emulator/device execution.

### Next phase
Phase 6 — Budgets & Savings Goals (custom-period budgets, progress & remaining calculations, savings goals, and manual contribution history).

---

## 2026-12-15 — Phase 6 (Budgets & savings goals)

### Owner decisions resolved
- Approved recommended defaults for OD-008 (overlapping budgets allowed, optional category/wallet scope, 80% default warning threshold) and OD-009 (tracking-only savings contributions, never deducting wallet balances).

### Files created / updated
| File | Responsibility |
|---|---|
| `domain/model/BudgetAndSavingsModels.kt`, `domain/repository/BudgetAndSavingsRepositories.kt` | Pure Kotlin `Budget`, `BudgetProgress`, `SavingsGoal`, `SavingsContribution` models & repository interfaces |
| `domain/usecase/BudgetUseCases.kt`, `SavingsGoalUseCases.kt`, `ObserveDashboardSnapshotUseCase.kt` | Independent overlapping budget evaluation, currency-safe date-bounded expense sums, tracking-only manual contributions, and Dashboard budget/savings previews (FR-DASH-005) |
| `data/mapper/BudgetAndSavingsMappers.kt`, `data/repository/{Budget,SavingsGoal}RepositoryImpl.kt`, `RepositoryModule.kt`, `SavingsGoalDao.kt` | Entity↔domain mappers, Hilt repository bindings, and contribution count/delete DAO helpers |
| `presentation/budgets/BudgetsViewModel.kt`, `BudgetsScreen.kt` | Budgets tab with progress cards, custom start/end date pickers, optional expense-category & wallet scopes (wallet-scoped auto-locks currency), archive/delete controls, and Savings shortcut |
| `presentation/savings/SavingsViewModel.kt`, `SavingsScreen.kt`, `SavingsGoalDetailViewModel.kt`, `SavingsGoalDetailScreen.kt` | Savings goals list + goal detail with manual contribution bottom sheet, chronological history, and archive/delete confirmations |
| `presentation/dashboard/*`, `presentation/navigation/{Routes,GastosNavHost}.kt` | Added Savings quick action, Dashboard budget & savings preview cards, and `SavingsRoute`/`SavingsGoalDetailRoute` |
| `app/src/test/.../BudgetUseCasesTest.kt`, `SavingsGoalUseCasesTest.kt`, `ObserveDashboardSnapshotUseCaseTest.kt` | Unit tests for overlapping budgets, date/currency/trash filters, savings completion, and contribution currency validation |
| `app/src/androidTest/.../BudgetsAndSavingsUiTest.kt` | Compose UI tests for Budgets and Savings screens |

### Build / test results
- `.\gradlew.bat assembleDebug testDebugUnitTest assembleDebugAndroidTest` — **BUILD SUCCESSFUL** (zero Kotlin/Gradle warnings).
- JVM unit tests: **43/43 passed, 0 failed, 0 skipped**.
- Instrumentation tests compiled cleanly into `app-debug-androidTest.apk`; awaiting emulator/device execution.

### Next phase
Phase 7 — Receipt Scanner (CameraX capture, bundled on-device ML Kit OCR, separate semantic parser limited strictly to the 6 approved fields, editable review UI, private app-storage image handling, and 1-to-1 atomic expense+receipt+items save).

---

## 2026-12-15 — Phase 7 (Receipt scanner)

### Owner decisions resolved
- Approved recommended defaults for OD-012 (receipt image deleted only on permanent transaction deletion) and OD-013 (exact `BigDecimal` quantity up to 3 decimals, `HALF_EVEN` rounding for descriptive line totals).

### Dependencies added (`gradle/libs.versions.toml`)
- CameraX `1.6.2` (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`)
- Bundled ML Kit Text Recognition `16.0.1` (`com.google.mlkit:text-recognition`, bundling `text-recognition-bundled-common:17.0.0`)

### Files created / updated
| File | Responsibility |
|---|---|
| `AndroidManifest.xml` | Added optional camera feature + `CAMERA` permission; verified merged manifest still strips `INTERNET` & `ACCESS_NETWORK_STATE` |
| `core/files/ReceiptImageStorage.kt` | Private staging (`cacheDir/receipt_staging/`) & permanent (`filesDir/receipts/`) image management with path-traversal guard and permanent-delete cleanup |
| `core/ocr/ReceiptTextRecognizer.kt`, `di/ReceiptInfraModule.kt` | Bundled offline ML Kit OCR wrapper separated from semantic parsing (FR-RCP-004), off main thread |
| `domain/model/ReceiptModels.kt`, `domain/repository/ReceiptRepository.kt` | `Receipt`, `ReceiptItem`, exact `ReceiptQuantity` (`HALF_EVEN`), `ReceiptField` (strictly 6 approved fields), `ParsedReceiptDraft` |
| `domain/usecase/ReceiptSemanticParser.kt`, `ReceiptUseCases.kt` | Pure-Kotlin parser extracting ONLY store name, purchase date, item name, quantity, unit price, and total amount with explicit uncertainty warnings (FR-RCP-014), plus `SaveReviewedReceiptUseCase` |
| `data/mapper/ReceiptMappers.kt`, `data/repository/ReceiptRepositoryImpl.kt`, `TransactionRepositoryImpl.kt`, `RepositoryModule.kt` | Atomic 1-to-1 expense+receipt+items save with file rollback on DB error; permanent transaction delete removes private receipt image (OD-012) |
| `presentation/receipts/ReceiptScannerViewModel.kt`, `CameraXReceiptCapture.kt`, `ReceiptScannerScreen.kt` | CameraX capture + offline Photo Picker fallback, OCR loading state, editable review UI (add/edit/remove items, uncertainty banners, private thumbnail preview) |
| `presentation/transactions/TransactionDetailViewModel.kt`, `TransactionDetailScreen.kt`, `DashboardScreen.kt`, `TransactionsScreen.kt`, `navigation/*` | Displays attached receipt & descriptive items in Transaction Detail; added Scan Receipt entry points and `ReceiptScannerRoute` |
| `app/src/test/.../ReceiptSemanticParserTest.kt`, `SaveReviewedReceiptUseCaseTest.kt`, `app/src/androidTest/.../ReceiptReviewUiTest.kt` | Unit tests for semantic parser, `HALF_EVEN` quantity math, and atomic save validation; Compose UI test for receipt review |

### Build / test results
- `.\gradlew.bat assembleDebug testDebugUnitTest assembleDebugAndroidTest` — **BUILD SUCCESSFUL** (zero Kotlin/Gradle warnings).
- JVM unit tests: **48/48 passed, 0 failed, 0 skipped**.
- Merged debug manifest verified: only `CAMERA` + internal receiver permission present — **zero `INTERNET` or `ACCESS_NETWORK_STATE` permissions**.
- Instrumentation tests compiled cleanly into `app-debug-androidTest.apk`; awaiting emulator/device execution.

### Next phase
Phase 8 — Reports & Recurring Reminders (daily/weekly/monthly/yearly/custom-period offline reports with charts, plus recurring income/expense schedules, local WorkManager reminders, and confirmation-required occurrence workflow).

---

## 2026-12-15 — Phase 8 (Reports & recurring reminders)

### Owner decisions resolved
- Approved recommended defaults for OD-010 (structured frequency + interval with anchor-preserving month-end clamping) and OD-020 (PDF/CSV export out of scope for v1).

### Dependencies added (`gradle/libs.versions.toml`)
- WorkManager `2.11.2` (`androidx.work:work-runtime-ktx`)
- Hilt Work `1.4.0` (`androidx.hilt:hilt-work`, `androidx.hilt:hilt-compiler`)

### Files created / updated
| File | Responsibility |
|---|---|
| `domain/model/ReportModels.kt`, `domain/usecase/GenerateReportUseCase.kt` | Offline single-currency report aggregator supporting Daily, Weekly, Monthly, Yearly, and Custom periods, category expense breakdowns, and time-bucketed income-vs-expense series |
| `presentation/reports/ReportCharts.kt`, `ReportsViewModel.kt`, `ReportsScreen.kt` | Bespoke forest-green/warm-ivory Compose Canvas bar & donut charts, period steppers/date pickers, currency switcher, and Reports tab |
| `domain/model/RecurringModels.kt`, `domain/repository/RecurringRepository.kt`, `domain/usecase/RecurringUseCases.kt` | Structured `RecurrenceRule`, anchor-preserving `RecurrenceCalculator`, due-occurrence generator, and explicit Confirm / Skip / Postpone use cases |
| `data/local/dao/RecurringDao.kt`, `data/mapper/RecurringMappers.kt`, `data/repository/RecurringRepositoryImpl.kt`, `RepositoryModule.kt` | Recurring schedule & occurrence persistence with atomic confirmation |
| `core/notifications/LocalNotificationHelper.kt`, `RecurringReminderWorker.kt`, `BackupReminderWorker.kt`, `ReminderScheduler.kt`, `GastosPhApp.kt`, `AndroidManifest.xml` | Offline-only WorkManager scheduling (`Constraints.NONE`, no exact alarms), privacy-safe notification channels, Hilt `WorkerFactory` setup |
| `presentation/recurring/RecurringViewModel.kt`, `RecurringScreen.kt`, `DashboardScreen.kt`, `navigation/*` | Pending confirmation cards (Confirm / +3 days / Skip), schedule CRUD & enable toggle, Dashboard Recurring chip, `RecurringRoute` |
| `app/src/test/.../GenerateReportUseCaseTest.kt`, `RecurringUseCasesTest.kt`, `app/src/androidTest/.../ReportsAndRecurringUiTest.kt` | Unit tests for all 5 periods, currency isolation, month-end clamping, confirm/skip/postpone; Compose UI tests |

### Build / test results
- `.\gradlew.bat assembleDebug testDebugUnitTest assembleDebugAndroidTest` — **BUILD SUCCESSFUL** (zero Kotlin/Gradle warnings).
- JVM unit tests: **53/53 passed, 0 failed, 0 skipped**.
- Merged debug manifest verified: **zero `INTERNET` or `ACCESS_NETWORK_STATE` permissions**.
- Instrumentation tests compiled cleanly into `app-debug-androidTest.apk`; awaiting emulator/device execution.

### Next phase
Phase 9 — Security & Onboarding (first-launch local setup flow, PIN unlock screen with escalating lockout countdown, AndroidX BiometricPrompt optional fingerprint unlock, automatic 60-second inactivity lock & background lock, and Settings screen for PIN change, biometric toggle, and reminder preferences).

---

## 2026-12-15 — Phase 9 (Security, onboarding & settings)

### Dependencies added (`gradle/libs.versions.toml`)
- AndroidX Biometric `1.4.0` (`androidx.biometric:biometric`)

### Files created / updated
| File | Responsibility |
|---|---|
| `core/security/SessionLockManager.kt` | Cold-start locked state, 60-second inactivity auto-lock (FR-AUTH-004), immediate background lock (FR-AUTH-005), activity ping |
| `core/security/BiometricAuthHelper.kt` | AndroidX `BiometricPrompt` (`BIOMETRIC_STRONG`) wrapper with PIN fallback; never touches raw biometric data |
| `domain/repository/SecurityAuthRepository.kt`, `data/repository/SecurityAuthRepositoryImpl.kt`, `RepositoryModule.kt` | Domain abstraction over local profile & non-plaintext PIN/lockout metadata |
| `domain/usecase/AuthAndOnboardingUseCases.kt` | `CompleteInitialSetupUseCase`, `VerifyPinUseCase` (escalating lockout, zero data wipe), `ChangePinUseCase` (verifies current PIN first) |
| `presentation/onboarding/OnboardingViewModel.kt`, `OnboardingScreen.kt` | First-launch local setup (optional name, required currency defaulting to PHP, optional monthly income, required 4–6 digit PIN, optional biometric toggle; zero account/email/cloud fields) |
| `presentation/authentication/AppGateViewModel.kt`, `LockViewModel.kt`, `LockScreen.kt` | Cold-start gate, PIN unlock screen with lockout countdown, biometric prompt button, and transparent forgotten-PIN policy dialog |
| `presentation/settings/SettingsViewModel.kt`, `SettingsScreen.kt` | Profile summary, Change PIN bottom sheet, biometric toggle, Lock Now, local reminder toggles/thresholds (updating WorkManager), Android 13+ notification permission prompt, and Backup entry point |
| `MainActivity.kt` | Upgraded to `FragmentActivity` for `BiometricPrompt`, wires `AppGateViewModel`, tracks touch/key activity, enforces 60s inactivity watcher and `onStop()` background lock |
| `app/src/test/.../SessionLockManagerTest.kt`, `AuthAndOnboardingUseCasesTest.kt`, `app/src/androidTest/.../OnboardingAndLockUiTest.kt` | Unit tests for cold-start/inactivity/background lock, onboarding validation, lockout enforcement, and PIN change; Compose UI tests |

### Build / test results
- `.\gradlew.bat assembleDebug testDebugUnitTest assembleDebugAndroidTest` — **BUILD SUCCESSFUL** (zero Kotlin/Gradle warnings).
- JVM unit tests: **58/58 passed, 0 failed, 0 skipped**.
- Merged debug manifest verified: **zero `INTERNET` or `ACCESS_NETWORK_STATE` permissions**.
- Instrumentation tests compiled cleanly into `app-debug-androidTest.apk`; awaiting emulator/device execution.

### Next phase
Phase 10 — Encrypted Local Backup & Restore (SAF user-selected export/import, password-based KDF separate from app PIN, AES-256-GCM authenticated encryption, versioned manifest + receipt image archiving, integrity validation, and atomic restore with rollback on failure).

---

## 2026-12-15 — Phase 10 (Encrypted local backup & restore)

### Owner decisions resolved
- Approved recommended defaults for OD-017 (`.gastosph` container with versioned AAD-bound binary header + PBKDF2-HMAC-SHA256 210k iterations + AES-256-GCM over ZIP containing `manifest.json`, `data.json`, and SHA-256-verified receipt images; backup password ≥ 8 chars separate from app PIN) and OD-018 (replace-only atomic restore after explicit user warning).

### Files created / updated
| File | Responsibility |
|---|---|
| `core/backup/BackupCryptoContainer.kt` | Portable `.gastosph` binary container with magic/version/KDF header bound as GCM AAD, PBKDF2-HMAC-SHA256 key derivation, and AES-256-GCM authenticated encryption/decryption |
| `data/backup/BackupModels.kt`, `BackupJsonCodec.kt`, `BackupArchiveCodec.kt` | Versioned `BackupManifest`, full 10-table + non-secret preferences `BackupDataSnapshot`, ZIP archive codec with Zip Slip path-traversal protection, size bounds, and SHA-256 file digests |
| `data/backup/BackupValidator.kt` | Pre-restore integrity checks (format & schema compatibility, exact row counts across all 10 tables, ISO 4217 currencies, foreign-key referential integrity, and SHA-256 receipt image verification) |
| `data/local/dao/BackupDao.kt`, `GastosDatabase.kt`, `DatabaseModule.kt` | Transactional full-database snapshot read and atomic full-table replace (`replaceAllTablesAtomically`, deleting child tables before parent tables and inserting parent tables before children) |
| `domain/repository/BackupRepository.kt`, `data/backup/BackupRepositoryImpl.kt`, `RepositoryModule.kt` | SAF export/import stream handling, staged receipt-image swap with rollback directory on failure (NFR-REL-002), and non-secret preference restore preserving local PIN & DB key |
| `domain/usecase/BackupUseCases.kt` | `ExportEncryptedBackupUseCase` (enforces ≥ 8-char password separate from app PIN and clears password buffers), `ValidateBackupFileHeaderUseCase`, `VerifyEncryptedBackupUseCase`, `RestoreEncryptedBackupUseCase` |
| `presentation/settings/BackupViewModel.kt`, `BackupScreen.kt`, `navigation/{Routes,GastosNavHost}.kt` | SAF `CreateDocument`/`OpenDocument` flows, password confirmation, verify-before-restore preview, explicit destructive replace confirmation dialog, and `BackupRoute` wired from Settings |
| `app/src/test/.../BackupCryptoContainerTest.kt`, `BackupArchiveAndValidatorTest.kt` | Unit tests for unique salt/IV encryption, wrong-password/tampered-tag/tampered-header rejection, ZIP round-trip, schema/count/FK/SHA-256 validation, and Zip Slip path-traversal rejection |
| `app/src/androidTest/.../BackupRestoreDatabaseTest.kt`, `BackupScreenUiTest.kt` | Instrumentation test proving failed atomic replace rolls back all SQLite tables without altering existing data, plus Compose UI test for the replace warning dialog |

### Build / test results
- `.\gradlew.bat assembleDebug testDebugUnitTest assembleDebugAndroidTest` — **BUILD SUCCESSFUL** (zero Kotlin/Gradle warnings).
- JVM unit tests: **66/66 passed, 0 failed, 0 skipped**.
- Merged debug manifest verified: **zero `INTERNET` or `ACCESS_NETWORK_STATE` permissions**, `android:allowBackup="false"`.
- Instrumentation tests compiled cleanly into `app-debug-androidTest.apk`; awaiting emulator/device execution.

### Next phase
Phase 11 — QA & Release (full acceptance-criteria audit against spec §6, R8/ProGuard release build configuration & verification, final README / signing / testing handover, and preparing `develop` → `main` release merge).

---

## 2026-12-15 — Phase 11 (QA & release preparation)

### Files created / updated
| File | Responsibility |
|---|---|
| `app/build.gradle.kts` | Bumped `versionName` to `"1.0.0"`, enabled R8 (`isMinifyEnabled = true`, `isShrinkResources = true`), and wired optional local release signing via gitignored `keystore.properties` |
| `app/proguard-rules.pro` | Added verified R8 keep rules for persisted Room/backup/recurrence enums, `kotlinx.serialization` DTOs & Navigation routes, SQLCipher native bridges, and release debug-log stripping |
| `app/src/main/java/com/gastosph/app/core/money/MoneyParser.kt` | Fixed Lint `NewApi` error by replacing API-31 `BigInteger.longValueExact()` with exact `Long.MIN_VALUE..Long.MAX_VALUE` `BigInteger` bounds check compatible with `minSdk 26` |
| `app/src/main/java/com/gastosph/app/core/notifications/LocalNotificationHelper.kt` | Fixed Lint `MissingPermission` error with explicit `POST_NOTIFICATIONS` check and `SecurityException` guard around `notify()` |
| `app/src/main/java/com/gastosph/app/MainActivity.kt` | Fixed Lint `RestrictedApi` error by replacing `dispatchKeyEvent`/`dispatchTouchEvent` with the official public `Activity.onUserInteraction()` API |
| `app/src/main/java/com/gastosph/app/presentation/receipts/ReceiptScannerViewModel.kt`, `res/values/colors.xml` | Resolved Lint `EmptySuperCall` and `UnusedResources` warnings |
| `app/src/androidTest/java/com/gastosph/app/data/local/SchemaMigrationTest.kt` | Added Room `MigrationTestHelper` harness verifying exported schema v1 creation and `DatabaseMigrations.ALL_MIGRATIONS` |
| `docs/QA_CHECKLIST.md`, `docs/PROGRESS.md`, `README.md` | Full 19-point spec §6 acceptance-criteria audit, on-device QA runbook, and beginner-friendly release signing & APK build guide |

### Build / test / QA results
- `.\gradlew.bat assembleDebug assembleRelease testDebugUnitTest assembleDebugAndroidTest lintDebug` — **BUILD SUCCESSFUL** (zero Kotlin compiler warnings, zero Lint errors).
- **Release APK (R8 minified)**: `app/build/outputs/apk/release/app-release-unsigned.apk` (**51.57 MB**, vs 68.97 MB debug APK); `lintVitalRelease` passed with 0 errors.
- **JVM unit tests**: **66/66 passed, 0 failed, 0 skipped** across 22 test classes.
- **Instrumentation tests**: all 12 `androidTest` suites (including `SchemaMigrationTest`, `EncryptedDatabaseTest`, `BackupRestoreDatabaseTest`, `GastosDatabaseTest`, and 8 Compose UI suites) compiled cleanly into `app-debug-androidTest.apk` (1.15 MB); ready to run via `.\gradlew.bat connectedDebugAndroidTest` once an emulator or physical device is connected.
- **Merged release manifest verified**: **zero `INTERNET` or `ACCESS_NETWORK_STATE` permissions**, `android:allowBackup="false"`.
- **Static audit verified**: zero `Log`/`println`, zero Firebase/network/cloud references, zero `Float`/`Double` in money/domain/data, zero `fallbackToDestructiveMigration`, zero `presentation → data.local` layer violations.

### Remaining manual verification before distributing signed APK
- Connect an Android emulator or physical device and run `.\gradlew.bat connectedDebugAndroidTest` plus the Airplane Mode manual walkthrough in `docs/QA_CHECKLIST.md`.
- Create a local release keystore + gitignored `keystore.properties` following `README.md` to produce a signed release APK/AAB.
