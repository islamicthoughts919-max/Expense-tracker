# ExpenseLens — Personal Expense Intelligence

A private, local-first Android expense tracker built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **DataStore**, and **WorkManager**.

## Features

- **Local-First & Private**: Transactions, categories, rules, and sync logs remain stored on your phone. No account or cloud backend required.
- **On-Device SMS Detection**: Optional runtime `READ_SMS` scanning for Indian bank, card, UPI, and ATM alerts (skips OTPs and promos).
- **Incremental Sync**: Independent per-source checkpoints with a 5-minute overlap window, hourly WorkManager sync, manual **Sync now**, and a full sync history log.
- **Full Manual Control**: Create or edit any transaction field (amount, type, category, merchant, channel, payment method, date/time, notes, tags). Manual edits are protected with field-level overrides so future syncs never overwrite them.
- **Split Transactions & Review Inbox**: Validate multi-category splits, resolve low-confidence items, merge likely duplicates, or mark items as ignored tombstones.
- **Analytics & Insights**: Gross vs net expense (after refunds), income, cash flow, transfers/ATM excluded from spend, category donut, cash flow trend bars, online vs offline comparison, top merchants, payment methods, and interactive spending calendar heatmap.
- **Custom Categories & Rules**: Create, edit, archive, merge, and safely delete/reassign categories and subcategories, plus automated merchant rules.
- **Import, Export & Encrypted Backup**: Bank statement CSV import (with preview & dedup), CSV export, and Android Keystore AES-256-GCM encrypted backup/restore.

## Download the APK directly from GitHub

1. Push this repository to GitHub.
2. Open the **Actions** tab → click the latest **Build ExpenseLens APK** workflow run.
3. Scroll down to **Artifacts** and download **`ExpenseLens-debug-apk`**.
4. Unzip it on your phone (or PC) to get **`ExpenseLens-debug.apk`**, then tap to install (allow *Install unknown apps* if prompted).

### Creating a permanent GitHub Release

- **Manual**: Go to **Actions → Build ExpenseLens APK → Run workflow**, check **Publish APK as a GitHub Release**, and click **Run workflow**.
- **By Tag**: Push a version tag like `git tag v1.0.0 && git push origin v1.0.0`.

## Building locally

```bash
# Ensure a debug keystore exists (Android Studio creates one automatically)
keytool -genkeypair -keystore debug.keystore -storepass android -alias androiddebugkey \
  -keypass android -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=Android Debug,O=Android,C=US"

./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

The built APK will be at `app/build/outputs/apk/debug/app-debug.apk`.

## Optional GitHub Secrets

- `DEBUG_KEYSTORE_BASE64`: Optional base64-encoded debug keystore so future CI builds sign identically for in-place upgrades.
- `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`: Optional secrets to also build a signed `ExpenseLens-release.apk` on tagged releases.

## Notes

- Gmail API incremental OAuth sync requires configuring a Google Cloud OAuth 2.0 Client ID for the read-only Gmail scope. Until configured, use SMS scanning and CSV statement import.
- All financial records are stored locally in Android's private Room/SQLite database; exported backups are encrypted with AES-256-GCM using keys stored in Android Keystore.
