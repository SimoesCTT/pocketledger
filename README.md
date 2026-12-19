# PocketLedger


<!-- payhip-funnel -->
> **▶ Get PocketLedger ready to use:** [Buy on Payhip — instant download](https://payhip.com/b/fpbvD?utm_source=github&utm_medium=readme&utm_campaign=pocketledger) · Support: amexsimoes@gmail.com
> Prefer building from source? This repo has you covered — see the install/build docs below.
<!-- /payhip-funnel -->

**PocketLedger 1.3.2** is the offline ledger & invoicer for freelancers and sole traders — an offline-first personal finance and invoicing app for Android, written in Kotlin with Jetpack Compose, storing ledger data in a local SQLite database.

**No INTERNET permission. No account. No cloud. No ads. No trackers. Your ledger never leaves your phone.**

![PocketLedger demo](docs/assets/pocketledger-demo.gif)

Landing page copy, search phrases and FAQ: [docs/LANDING.md](docs/LANDING.md) · [docs/index.html](docs/index.html) · Buy for US$4.99 on [Payhip](https://payhip.com/b/fpbvD) (one payment, no subscription).

## Included in this release

- **Receipt scanner (offline OCR)**: photograph a receipt with the system camera or pick one from the gallery; the bundled on-device ML Kit model reads it, and PocketLedger pre-fills shop, total, date, category and line items for you to check before saving. No CAMERA permission (the camera app captures), no upload, camera copy deleted after scanning. Paste-receipt-text fallback included.
- **Recurring transactions**: weekly/monthly/yearly rules for rent, subscriptions and salary. Due occurrences post automatically when the app opens (missed ones included, capped at 60), monthly rules keep their anchor day (31 Jan → 28 Feb → 31 Mar), pause/resume/edit/delete, committed-per-month total.
- **Charts**: category donut with percentages, income-vs-expenses grouped bars for 6 months, daily-spending bars for the selected month with peak day, plus the existing trend and category breakdown.
- **Business suite**: business profile (name, address, UEN/GST tax ID, tax label/rate — Singapore GST 9% default, payment instructions, default terms); clients; quotations; **tax invoices** with line items, quantities, discount, tax-exclusive or tax-inclusive pricing, automatic INV/QUO/RCT numbering, due dates and overdue flagging; quote-to-invoice conversion; **issue receipts** (mark paid → numbered receipt PDF + income recorded in the ledger); outstanding/paid-this-month summary; **contracts** from a service-agreement template (scope, term, fees, IP, confidentiality, termination, liability cap, governing law, signature blocks, typed-name signature recording); PDF export and text share for every document.
- **Export**: all-transactions CSV, this-month CSV, full JSON backup (transactions + budgets + recurring + currency) with JSON restore, and a this-month PDF report (totals, categories vs budgets, accounts, every transaction) generated offline.

- Monthly overview: net position, income, expenses, recent activity, and a six-month spending trend.
- Month-by-month dashboard navigation, including historical month review.
- Spending breakdown by category with proportional bars and remaining/over-budget amounts for categories with budgets.
- Income and expense transactions with description, amount, category, date, account, and optional note.
- Transaction editing and deletion.
- Search across transaction descriptions, categories, notes, and account names.
- Activity filters for all transactions, income, and expenses.
- Category budgets with monthly progress and over-budget indicators.
- CSV export and import through Android's document picker.
- Display currency selection: SGD, USD, EUR, GBP, AUD, INR, and JPY.
- Local SQLite persistence; data remains available after closing and reopening the app.
- Unit tests for money parsing, CSV round-tripping/validation, account balances, savings rate and import de-duplication.
- Insights: savings rate, average daily spend and largest expense for the selected month.
- All-time balance per account (Main account, Cash, savings, and any account label you use).
- Duplicate a transaction for today in one tap (rent, subscriptions, regular income).
- Remove a category budget.
- CSV re-import skips exact duplicates instead of doubling your ledger.

## Requirements

- Android Studio with Android SDK Platform 34 installed.
- JDK 17.
- Android Gradle Plugin 8.5.2 / Gradle 8.7 (Gradle will resolve dependencies from Google Maven and Maven Central on the first build).
- Minimum Android version: Android 8.0 (API 26).

## Build on openSUSE

Install Android Studio and Android SDK Platform 35, then open this folder in Android Studio and allow Gradle sync to complete.

Alternatively, with JDK 17 and Gradle 8.7 available on `PATH`:

```bash
gradle -p . testDebugUnitTest

gradle -p . assembleDebug
```

The debug APK is created at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Install on a connected device with:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The included `gradlew` launcher delegates to a locally installed Gradle. The standard wrapper distribution configuration is in `gradle/wrapper/gradle-wrapper.properties`; the wrapper JAR is not bundled. Android Studio can also import and build the project directly.

## CSV format

PocketLedger uses a UTF-8 CSV file with this header:

```csv
title,amount_minor,type,category,date,account,note
```

`amount_minor` is an integer number of hundredths (for example, `12345` means 123.45). `type` must be `INCOME` or `EXPENSE`. Dates use ISO format `YYYY-MM-DD`. Fields are quoted and escaped according to standard CSV quoting rules. Import appends valid rows; it does not overwrite existing transactions.

## Data and privacy

- All ledger records and preferences are stored in the app's private SQLite database on the device.
- The app declares no internet permission and includes no analytics, advertising, tracking, or remote sync code.
- CSV/JSON/PDF export and CSV/JSON import are explicit user-initiated actions using Android's system document picker. Receipt photos are read by the bundled on-device OCR model and are not transmitted or retained.
- Changing the display currency does not convert historical amounts or perform foreign-exchange calculations. It changes only the currency label/symbol used for display. Set the currency before entering transactions in that currency.
- CSV backups may contain sensitive financial information. Store and share them carefully.

## Known scope boundaries

This release is a personal ledger, not a bank aggregator. It does not connect to bank accounts, provide tax advice, calculate investment performance, sync between devices, or convert currencies. It does not require or collect personal identity information.

## Project structure

```text
PocketLedger/
├── app/
│   ├── src/main/java/com/simoesctt/pocketledger/
│   │   ├── MainActivity.kt
│   │   ├── data/
│   │   │   ├── CsvCodec.kt
│   │   │   ├── LedgerDatabase.kt
│   │   │   ├── LedgerViewModel.kt
│   │   │   ├── Models.kt
│   │   │   └── Money.kt
│   │   └── ui/theme/Theme.kt
│   └── src/test/java/com/simoesctt/pocketledger/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
└── docs/PRIVACY_POLICY.md
```

## Privacy

No INTERNET permission, no account, no analytics, no ads, no trackers. Ledger data stays in the app's private SQLite database; CSV import/export happens only when you pick a file. See [docs/PRIVACY_POLICY.md](docs/PRIVACY_POLICY.md).

## Install

Buy PocketLedger from SimoesCTT (Payhip / Stripe / itch.io / Huawei AppGallery when listed) and install the signed APK, or build it yourself from source above.

## Licence

PocketLedger Source-Available Licence 1.0 — see [LICENSE](LICENSE). Individuals may use, modify and redistribute with the licence included; Linux distributions may not package or redistribute it without prior written permission.

## 1.2.0 improvements

- Insights card: savings rate, average daily spend, largest expense.
- All-time account balances.
- One-tap duplicate transaction for today; remove category budgets.
- CSV import de-duplication with skipped-duplicate count.
- Negative balances format correctly (e.g. -S$12.34).
- Package renamed to `com.simoesctt.pocketledger`; version code 3.

## 1.3.2 improvements

- Fix bottom navigation and business button text wrapping (single-line labels).
- Version code 6.

## 1.3.1 improvements

- Offline receipt scanner (bundled ML Kit OCR, camera/gallery/paste) with total/date/category/line-item parsing.
- Recurring transactions with automatic posting, anchor-day monthly rules and committed-per-month total.
- Donut, income-vs-expense and daily-spending charts.
- Monthly CSV, full JSON backup/restore, and PDF monthly report export.
- Database v2/v3 migrations add recurring and business tables; existing ledgers upgrade in place. JSON backup includes clients, documents, contracts and business profile.
- Version code 5 (1.3.1: INTERNET permission removed, ARM-only APK).
