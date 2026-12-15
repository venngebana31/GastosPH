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
| OD-004 | Currency metadata & minor units | Open | Recommend `java.util.Currency.defaultFractionDigits` for minor units, `Long` storage, `BigDecimal` only at parse/format boundaries | Phase 3 |
| OD-005 | Cross-currency transfers | Open | Recommend: not in first release; same-currency transfers only if approved | Phase 5 |
| OD-006 | Wallet opening balance & archive | Open | Recommend opening balance stored on wallet (may be 0, may be negative for credit-style wallets only if approved); archive hides wallet but keeps history | Phase 3/5 |
| OD-007 | Income categories & type rules | Open | Recommend separate INCOME/EXPENSE categories (no BOTH); income defaults: Salary, Business, Freelance, Allowance, Gifts, Interest, Others | Phase 3 |
| OD-008 | Budget overlap & wallet scope | Open | Recommend overlaps allowed (each budget evaluated independently); optional wallet scope; warning threshold user-set, default 80% | Phase 6 |
| OD-009 | Savings contribution ↔ wallet | Open | Recommend tracking-only contributions (no wallet deduction) for first release | Phase 6 |
| OD-010 | Recurrence rule format & month-end | Open | Recommend structured enum (DAILY/WEEKLY/MONTHLY/YEARLY + interval); month-end clamps to last day of month | Phase 8 |
| OD-011 | Trash retention / permanent delete | Open | Recommend transaction-only trash, retained until user empties it (no auto-purge) | Phase 5 |
| OD-012 | Receipt image retention | Open | Recommend image deleted only on permanent transaction deletion | Phase 7 |
| OD-013 | Quantity precision & line rounding | Open | Recommend quantity stored as scaled `Long` (3 decimals); line total = HALF_EVEN rounding to minor units | Phase 7 |
| OD-014 | PIN retry policy & forgotten PIN | Open | Recommend escalating delays (e.g. 30s after 5 failures, doubling, capped); no data wipe; forgotten PIN = reinstall + restore from encrypted backup | Phase 3/9 |
| OD-015 | Database encryption library | Open (candidate) | SQLCipher for Android (`net.zetetic:sqlcipher-android`, latest 4.21.0) with Room `SupportOpenHelperFactory`; licence and 16 KB page-size support to be confirmed | Phase 3 |
| OD-016 | DB key lifecycle | Open | Recommend random 256-bit DB key wrapped by an Android Keystore AES-GCM key; not derived from PIN; device-bound; portability via backups only | Phase 3 |
| OD-017 | Backup format & crypto parameters | Open | Recommend ZIP payload encrypted with AES-256-GCM, key from Argon2id or PBKDF2-HMAC-SHA256 (vetted library), versioned manifest | Phase 10 |
| OD-018 | Restore replace vs merge | Open | Recommend replace-only for first release (simpler, atomic) | Phase 10 |
| OD-019 | Final fonts | Open | Using platform Serif / SansSerif placeholders. Candidates: Lora + Inter (bundled, offline) | Phase 4 |
| OD-020 | PDF/CSV export in first release | Open | Recommend out of scope for first release | Phase 8 |

## Implementation decisions (within approved scope)

| ID | Decision | Rationale |
|---|---|---|
| ID-001 | Manifest removes `INTERNET` / `ACCESS_NETWORK_STATE` permissions | Enforces offline-only scope (NFR-SEC-006/007) even if a library declares them |
| ID-002 | `allowBackup=false` + exclude-all data extraction rules | Android Auto Backup would upload data to Google cloud, violating "no cloud" |
| ID-003 | Dynamic color disabled; light theme only | Keep approved forest-green / ivory brand; dark theme not specified |
| ID-004 | Custom outline icons instead of `material-icons-extended` | Avoid very large dependency; restrained outline style |
| ID-005 | Kotlin via AGP 9 built-in support; KGP pinned to 2.4.21 | AGP 9 default; newer KGP needed for current Compose/AndroidX metadata |
| ID-006 | App display name "GastosPH" | Owner choice 2026-12-15 |

## Proposed (not implemented, needs approval)
- `FLAG_SECURE` on the activity to hide financial data from screenshots and the
  Recents thumbnail. Recommended for a finance app; changes user-visible behavior.
