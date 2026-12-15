# Decision Register

Tracks the open decisions from spec §32 plus decisions made during implementation.
Status: **Resolved** (approved by project owner), **Adopted** (technical choice made
within approved scope, may be revisited), **Open** (needs owner input before the
phase that depends on it).

| ID | Decision | Status | Outcome / recommendation | Needed by |
|---|---|---|---|---|
| OD-001 | Application ID & package | **Resolved** 2026-12-15 | `com.gastosph.app` | — |
| OD-002 | min / compile / target SDK | **Resolved** 2026-12-15 | minSdk 26 (owner). compileSdk 37 (latest installed), targetSdk 36 (adopted; raise to 37 after reviewing its behavior changes) | — |
| OD-003 | Stable dependency versions | **Adopted** (foundation libs) | See `gradle/libs.versions.toml`. AGP 9.3.3 chosen to match Android Studio 2026.1.3; Compose BOM `2026.09.00` (Compose 1.12.1) chosen to match installed `android-37.0` SDK (`2026.11.01`/`2026.12.00` require API `37.1`). Re-verify for each new library. | Each phase |
| OD-004 | Currency metadata & minor units | **Resolved** 2026-12-15 | `Long` minor units + ISO 4217 code (`java.util.Currency.defaultFractionDigits`), `BigDecimal` only at parse/format boundaries (`core/money/`) | — |
| OD-005 | Cross-currency transfers | **Resolved** 2026-12-15 | Out of first release (income & expense only; no cross-currency transfers or guessed exchange rates) | — |
| OD-006 | Wallet opening balance & archive | **Resolved** 2026-12-15 | Opening balance stored on wallet (`opening_balance_minor`); archiving hides wallet while preserving transaction history; FK `RESTRICT` prevents physical deletion with existing transactions | — |
| OD-007 | Income categories & type rules | **Resolved** 2026-12-15 | Separate `INCOME`/`EXPENSE` categories (no `BOTH`); seeded defaults: 12 expense + 7 income (Salary, Business, Freelance, Allowance, Gifts, Interest, Others) | — |
| OD-008 | Budget overlap & wallet scope | **Resolved** 2026-12-15 | Overlapping budgets allowed (each evaluated independently); optional category & wallet scope; warning threshold configurable (default 80%) | — |
| OD-009 | Savings contribution ↔ wallet | **Resolved** 2026-12-15 | Tracking-only contributions (never silently deduct or duplicate wallet expenses, per FR-SAV-006) | — |
| OD-010 | Recurrence rule format & month-end | **Resolved** 2026-12-15 | Structured `DAILY`/`WEEKLY`/`MONTHLY`/`YEARLY` + positive interval (`<FREQ>:<INTERVAL>`); anchor-preserving month-end clamping (`RecurrenceCalculator`, e.g. Jan 31 → Feb 28/29 → Mar 31) | — |
| OD-011 | Trash retention / permanent delete | **Resolved** 2026-12-15 | Transaction-only trash; items stay until explicitly restored or permanently deleted by the user (no automatic purge) | — |
| OD-012 | Receipt image retention | **Resolved** 2026-12-15 | Private app-storage images (`filesDir/receipts/`) are retained while active or in trash and deleted only when the linked transaction is permanently deleted | — |
| OD-013 | Quantity precision & line rounding | **Resolved** 2026-12-15 | Exact `BigDecimal` quantity up to 3 decimal places (`ReceiptQuantity`, never `Float`/`Double`); descriptive line totals rounded `HALF_EVEN` to currency minor units | — |
| OD-014 | PIN retry policy & forgotten PIN | **Resolved** 2026-12-15 | Escalating delays (0s for attempts 1–4; 30s on 5th, doubling up to 15 min cap); never wipes data; forgotten PIN requires reinstall + restoring from encrypted backup (`PinAttemptPolicy`) | — |
| OD-015 | Database encryption library | **Resolved** 2026-12-15 | SQLCipher for Android (`net.zetetic:sqlcipher-android:4.21.0`, BSD-style Community Edition) with Room `SupportOpenHelperFactory` (`DatabaseModule`) | — |
| OD-016 | DB key lifecycle | **Resolved** 2026-12-15 | Random 256-bit DB key wrapped via Android Keystore AES-256-GCM (`AndroidKeystoreCipher` + `DatabaseKeyManager`); independent of PIN; device-bound; cross-device portability via encrypted backups | — |
| OD-017 | Backup format & crypto parameters | **Resolved** 2026-12-15 | `.gastosph` container: versioned binary header (ASCII magic `"GASTOSPH"`, format version, KDF iterations, random 16-byte salt, random 12-byte IV, bound as GCM AAD) + PBKDF2-HMAC-SHA256 (210k iterations) + AES-256-GCM over ZIP (`manifest.json`, `data.json`, `receipts/*` with SHA-256 checksums); backup password ≥ 8 chars separate from app PIN | — |
| OD-018 | Restore replace vs merge | **Resolved** 2026-12-15 | Replace-only atomic restore (`BackupDao.replaceAllTablesAtomically` + staged receipt image swap with rollback on error) after decryption, integrity verification, and explicit user confirmation dialog | — |
| OD-019 | Final fonts | Open | Using platform Serif / SansSerif placeholders. Candidates: Lora + Inter (bundled, offline) | Phase 4 |
| OD-020 | PDF/CSV export in first release | **Resolved** 2026-12-15 | Out of scope for the first release (offline in-app reports + encrypted backups cover v1) | — |

## Implementation decisions (within approved scope)

| ID | Decision | Rationale |
|---|---|---|
| ID-001 | Manifest initially removed `INTERNET` / `ACCESS_NETWORK_STATE`; later scoped by ID-010 | Superseded for `INTERNET` by owner-approved GitHub Releases self-updater (ID-010); financial data remains 100% offline |
| ID-002 | `allowBackup=false` + exclude-all data extraction rules | Android Auto Backup would upload data to Google cloud, violating "no cloud" |
| ID-003 | Dynamic color disabled; light theme only | Keep approved forest-green / ivory brand; dark theme not specified |
| ID-004 | Custom outline icons instead of `material-icons-extended` | Avoid very large dependency; restrained outline style |
| ID-005 | Kotlin via AGP 9 built-in support; KGP pinned to 2.4.21 | AGP 9 default; newer KGP needed for current Compose/AndroidX metadata |
| ID-006 | App display name "GastosPH" | Owner choice 2026-12-15 |
| ID-007 | Standard Android Keystore (`AES/GCM/NoPadding`) + `PBKDF2WithHmacSHA256` (210k iterations) instead of `security-crypto` | `androidx.security:security-crypto` is deprecated; built-in JCA/Keystore APIs on API 26+ are vetted, non-deprecated, and have zero third-party crypto dependency |
| ID-008 | Room v1 schema exported to `app/schemas/` + `DatabaseMigrations` (no destructive fallback) | Guarantees migration testability and prevents accidental production data loss (spec §26) |
| ID-009 | Removed 1-minute inactivity and background auto-lock (owner request 2026-12-15) | Supersedes spec FR-AUTH-004 & FR-AUTH-005 per project owner; app remains locked on cold start and whenever the user taps "Lock now" in Settings |
| ID-010 | Scoped GitHub Releases self-updater (`INTERNET` + `REQUEST_INSTALL_PACKAGES` + `FileProvider`) (owner request 2026-12-15) | Read-only HTTPS check against `https://api.github.com/repos/venngebana31/GastosPH/releases/latest` + SHA-256-verified APK download & install; all financial data, Room/SQLCipher DB, OCR, and backups remain 100% offline and local-only |

## Proposed (not implemented, needs approval)
- `FLAG_SECURE` on the activity to hide financial data from screenshots and the
  Recents thumbnail. Recommended for a finance app; changes user-visible behavior.
