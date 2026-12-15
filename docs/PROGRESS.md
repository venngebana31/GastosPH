# Development Progress

Status legend: ✅ verified (built + tested) · 🟡 in progress · ⬜ not started.
A feature is only marked ✅ when its implementation and tests have been verified (spec §17).

## Phase overview (spec §30)

| Phase | Scope | Status |
|---|---|---|
| 1 | Environment & repository | ✅ |
| 2 | Architecture foundation (package, SDKs, versions, Hilt, navigation skeleton, README) | ✅ |
| 3 | Database & security foundation (money/date models, Room schema, encryption strategy) | ⬜ — blocked on OD-004, OD-006, OD-007, OD-014, OD-015, OD-016 |
| 4 | Design system | ⬜ (preliminary theme only) |
| 5 | Core finance: wallets, categories, transactions, trash, dashboard | ⬜ |
| 6 | Budgets & savings | ⬜ |
| 7 | Receipt scanner (CameraX + bundled ML Kit OCR) | ⬜ |
| 8 | Reports & recurring reminders | ⬜ |
| 9 | Security: PIN, biometric, lock lifecycle, Keystore | ⬜ |
| 10 | Encrypted backup & restore | ⬜ |
| 11 | QA & release | ⬜ |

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
