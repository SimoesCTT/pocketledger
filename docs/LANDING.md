# PocketLedger — landing page copy

Canonical copy for the landing page (`docs/index.html`), store listings and
AI Lounge. Keep the headline, audience line and no-INTERNET line identical
everywhere so search engines and people see one consistent product.

![PocketLedger demo](assets/pocketledger-demo.gif)

## Headline

**PocketLedger — the offline ledger & invoicer for freelancers and sole traders**

## Sub-headline

Track income and expenses, scan receipts, and send quotes, GST tax invoices,
receipts and contracts — entirely on your Android phone.

**No INTERNET permission. No account. No cloud. No ads. No trackers.
Your ledger never leaves your phone.**

## Call to action

- Buy PocketLedger for **US$4.99** on Payhip: https://payhip.com/b/fpbvD
  (one payment, no subscription)
- Source and releases: https://github.com/SimoesCTT/pocketledger
- Privacy policy: [PRIVACY_POLICY.md](PRIVACY_POLICY.md)

## Who it is for

- **Freelancers** who invoice clients and want their books off the cloud
- **Sole traders and one-person businesses** who need quotes, tax invoices,
  receipts and simple contracts without a subscription accounting suite
- Anyone who wants a **private expense tracker with no account** — no sign-up,
  no bank login, no data leaving the device

## What it does

- **Offline expense & income tracker** — monthly net, category budgets,
  savings rate, average daily spend, six-month trend, balance per account
- **Receipt scanner with offline OCR** — photograph a receipt; the bundled
  on-device model fills in shop, total, date, category and line items.
  No upload, no CAMERA permission, photo deleted after scanning
- **Freelancer invoicing** — clients, quotations, GST tax invoices
  (tax-inclusive or tax-exclusive, discount, automatic INV/QUO/RCT numbering,
  due dates, overdue flagging), quote-to-invoice conversion, numbered
  receipts that record the income in your ledger
- **Contracts** — service-agreement template with scope, fees, IP,
  confidentiality, termination and signature blocks, exported as PDF
- **Recurring transactions** — rent, subscriptions and salary post
  automatically when due
- **Charts** — category donut, income vs expenses, daily spending
- **Your data, your files** — CSV export/import with duplicate protection,
  full JSON backup/restore, PDF monthly report; everything generated offline
- Display currency: SGD, USD, EUR, GBP, AUD, INR, JPY (Singapore GST 9%
  default, adjustable tax label and rate)

## Why offline matters

PocketLedger declares **no INTERNET permission** in its Android manifest —
the permission the bundled OCR library would normally add is explicitly
removed, and the OCR model ships inside the APK. The app cannot phone home,
sync to a cloud, or show ads, because it has no network access at all.
Ledger data lives in a private SQLite database on your phone; exports happen
only when you pick a file yourself.

## Search phrases this page targets

Use these phrases naturally in headings, listings and posts — do not
keyword-stuff them into a list on public pages.

Primary:

- offline ledger app for Android
- offline invoicing app for freelancers
- sole trader bookkeeping app
- expense tracker with no account
- private finance app, no cloud
- receipt scanner with offline OCR
- GST invoice app (Singapore)
- invoice maker with no subscription
- budget tracker with no ads

Long-tail / question phrases (answered in the FAQ below):

- invoice app that works without internet
- bookkeeping app that does not upload my data
- Android finance app with no INTERNET permission
- freelancer invoice and expense tracker in one app
- scan receipts without uploading them
- one-time payment invoicing app, no monthly fee

## FAQ

**Does PocketLedger work without internet?**
Yes — completely. It has no INTERNET permission, so every feature, including
receipt scanning and PDF invoices, works offline on the phone.

**Do I need an account?**
No. There is no sign-up, no login and no cloud service. Install it and start
entering transactions.

**Is it good for freelancers and sole traders?**
Yes. Alongside the personal ledger it has clients, quotations, GST tax
invoices, issued receipts and contracts, with outstanding/paid summaries —
the paperwork a one-person business actually sends.

**Where is my financial data stored?**
In a private SQLite database on your device. You can export CSV, JSON backup
and PDF reports whenever you choose; nothing is transmitted by the app.

**Is there a subscription?**
No. PocketLedger is a one-time US$4.99 purchase on Payhip.

**Does it connect to my bank?**
No. PocketLedger is a personal ledger, not a bank aggregator, and it does
not provide tax or financial advice.

## Demo asset

- Animated demo (540×960 GIF, ~9.9 s loop, built from real 1.3.2
  screenshots): [assets/pocketledger-demo.gif](assets/pocketledger-demo.gif)
- Poster frame: [assets/pocketledger-demo-poster.png](assets/pocketledger-demo-poster.png)
- Regenerate after UI changes from fresh screenshots; keep the
  "NO INTERNET PERMISSION" badge on the first and last frames.
