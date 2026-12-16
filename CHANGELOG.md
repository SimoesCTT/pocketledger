## 1.3.2
- Fix bottom navigation and business button text wrapping (single-line labels).

# Changelog

## 1.3.1

- Removed INTERNET and ACCESS_NETWORK_STATE permissions that the bundled ML Kit OCR library adds via manifest merger — PocketLedger stays offline, OCR model ships in the APK.
- ARM-only native libraries (dropped x86/x86_64 emulator ABIs) and resource shrinking to cut APK size.
- Version code 5.

## 1.3.0

- Receipt scanner: offline on-device OCR (bundled ML Kit Latin model) from camera, gallery or pasted text; parses shop, total, date, category and line items into a draft expense you check before saving. No CAMERA or INTERNET permission; camera copy deleted after scanning.
- Recurring transactions: weekly/monthly/yearly, automatic posting of due and missed occurrences (cap 60), anchor-day monthly handling, pause/resume, committed-per-month total.
- Charts: category donut, 6-month income-vs-expenses bars, daily-spending bars with peak day.
- Export: this-month CSV, full JSON backup + restore (transactions, budgets, recurring, currency), PDF monthly report.
- Business suite: business profile with tax ID/rate, clients, quotations, tax invoices (line items, discount, tax-inclusive/exclusive, auto numbering, overdue), quote-to-invoice, issue numbered receipts with income recorded to the ledger, outstanding summary, contract template generator with signature recording, PDF/share for all documents.
- Database schema v2 (recurring) and v3 (business) with in-place migrations; JSON backup covers business data.
- Version code 4.

## 1.2.0

- Insights: savings rate, average daily spend, largest expense.
- All-time balance per account.
- Duplicate transaction for today; remove category budgets.
- CSV re-import skips exact duplicates.
- Fixed negative money formatting.
- Package `com.simoesctt.pocketledger`, version code 3.

## 1.1.0

- Dashboard can navigate to previous months and return to the current month.
- Monthly summary and recent activity follow the selected dashboard month.
- Added a spending-by-category breakdown with proportional indicators and budget headroom/overrun hints.
- Tightened money input validation to reject a dangling decimal separator and added oversized-value regression coverage.
- Android version code 2; version name 1.1.0.

## 1.0.0

- Initial offline-first personal finance tracker with transactions, budgets, CSV import/export, currency display preference, and spending trend.
