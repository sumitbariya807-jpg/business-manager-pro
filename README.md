# Business Manager Pro — Final Guide (v1.0.0)

An offline billing and accounting app for an event-setup business (mandap, lighting, furniture, coolers, carpets).
Java + XML, MVVM, Room, WorkManager, Material 3. No Firebase, no internet needed, no ads. Min Android 8.0 (API 26).

> **Important — please read.** This project was written and checked without an Android SDK: every source file
> is compiled against API stubs, the database migration and all 111 SQL queries are checked in SQLite, 59 unit tests
> pass, and the PDFs were rendered and inspected. It has **not** yet been built with Gradle or run on a phone.
> Expect to fix a few small things on the first Android Studio build (see *Troubleshooting*). Test with the
> sample data before entering real business data, and make a backup regularly.

---

## 1. Open, build and run (Windows, Android Studio)

1. Unzip `BusinessManagerPro-Final.zip`, e.g. to `C:\Projects\BusinessManagerPro` (avoid OneDrive folders and very long paths).
2. Android Studio → **File › Open** → choose the `BusinessManagerPro` folder (the one with `settings.gradle.kts`).
3. Wait for **Gradle sync** (first time downloads ~500 MB). If asked, use the Gradle wrapper and **JDK 17** (Settings › Build Tools › Gradle › Gradle JDK = *jbr-17* or newer).
4. Connect a phone (USB debugging on) or start an emulator with **API 34/35**.
5. Press **Run ▶**. The app opens on the Dashboard.
6. **Sample data (debug builds only):** on the Dashboard, *long-press the business name* → *Load sample data*. This creates the Milan Tower quotation (Rs. 36,150; Rs. 51,150 with the optional upgrade), invoices, payments, expenses, purchases and inventory. The same menu deletes all business records when you are done testing.
7. Release APK for your own phone: **Build › Generate Signed App Bundle / APK › APK**, create a keystore and **keep the keystore file and passwords safe** (you need them for every future update).

Run the tests: right-click `app/src/test/java` → *Run 'All Tests'* (59 unit tests, no phone needed), and
right-click `app/src/androidTest/java` → *Run* (20 device tests: database, migration, PDF, reports).

---

## 2. What is in the app

| Area | Where | What it does |
|---|---|---|
| Dashboard | Tab 1 | Revenue, received, pending, expenses, purchases, net profit for Today / Week / Month / FY / Year / Custom. Monthly chart, recent payments, expenses, purchases, top customers. **Every card is tappable** (opens the screen behind the number). |
| Quotations | Tab 2 | Items with quantity × rate (decimals allowed), units, discount, GST %, transport (fixed / per km / per trip / free), extra charges, **optional upgrades** (shown separately, can be selected later), notes and terms. PDF, WhatsApp, Gmail, print, save. Duplicate, convert to invoice. |
| Invoices | Tab 3 | Create directly or from a quotation. Draft / Unpaid / Partially paid / Paid / Overdue (calculated, never stored) / Cancelled. Partial payments, payment history, PDF with balance due. |
| Payments | ⋮ › Payments | Cash / UPI / Bank transfer / Cheque / Other with reference. Never more than the balance. **Possible-duplicate warning** (same customer, amount and date). Receipt PDF RCPT-YYYY-NNN. Advance payments without an invoice. |
| Pending payments | ⋮ › Pending payments | Filters: All pending, Due today, Overdue, Partially paid, Upcoming, Paid. WhatsApp reminder text (opens WhatsApp — **you press Send**, it never sends by itself). Mark resolved. |
| Reminders | automatic | Daily check at ~9 AM (WorkManager; survives reboot): before due, due today, overdue (daily), weekly summary, long-pending. One notification per invoice per day, never duplicated. Tap → opens the invoice. "Mark resolved" button. |
| Customers | 👥 icon | Search, add, edit, archive, detail with totals, history, call / WhatsApp. A customer with invoices cannot be deleted (archive instead). |
| Expenses | Tab 4 (Expenses) | Title, category, amount, date, mode, vendor/supplier, **receipt photo** (Android Photo Picker, no permission needed). Period + category filters and a pie chart. |
| Purchases | Tab 4 (Purchases) | Item, quantity × rate, supplier, amount paid / payable, **Asset / Expense / Job material** (with explanation), optional link to inventory (new item or existing), supplier payments, bill photo. |
| Suppliers | ⋮ › Suppliers | List with total purchased and payable; add / edit / delete. |
| Inventory | ⋮ › Inventory | Optional. Available / rented / damaged / borrowed. Rent out, return, mark damaged, repaired, borrow, return borrowed, corrections. Never allows negative stock. |
| Reports | Tab 5 | This FY / last FY (Apr–Mar), this / last calendar year, this / last month, all time. Profit & Loss (accrual), cash flow, month-by-month chart, expense pie, payment modes, customers (invoiced / received / outstanding), transport & labour, purchases by item. **Export PDF** and **Export CSV**. Assumptions printed on screen and in the PDF. |
| Settings | ⋮ › Settings | Theme (Light / Dark / System), number prefixes with live preview, default GST, reminder rules, check reminders now, notification status, **PIN lock + fingerprint**, lock timeout. |
| Business profile | ⋮ › Business profile | Name, logo, address, phone, email, GSTIN, bank / UPI details, default terms — printed on every PDF. |
| Backup | ⋮ › Backup and restore | **Back up now** → one .zip (database + logo + photos + info) saved where *you* choose (Drive, Downloads, pen drive). **Restore** shows what is inside and asks before replacing; a **safety copy** of current data is always made first ("Undo last restore"). **Export all data as CSV** for Excel/Sheets. |
| Security | — | PIN stored only as a PBKDF2 hash with salt; 5 wrong tries → 30 s wait; fingerprint optional; re-locks after the chosen timeout. Audit log of every create / update / delete / payment / backup / restore. Android auto-backup is off. |

### Selecting, deleting and signing (v1.1)
* **Select & delete:** in Quotations or Invoices, **long-press** a row to start selecting, tap more rows (or *Select all*), then **Delete**. Quotations already converted to an invoice, and invoices with payments, are skipped and listed.
* The 🗑 icon is also on every quotation / invoice screen and in the editor; each item line in the editor has its own 🗑.
* Invoices without payments can be deleted (draft, unpaid or cancelled). With payments: delete the payments first, or cancel the invoice.
* **Payment details** (bank / UPI) print only on invoices and on quotations marked **Accepted**.
* **Signature:** ⋮ › Business profile › *Choose signature photo* → Save. The paper background is removed automatically and the signature prints above *Authorised Signatory* on invoices and receipts. Quotations keep an empty box for a hand signature. It is included in backups.

### Rental days (v1.2)
* When an item's unit is **pcs**, the item dialog shows **Days**. Amount = quantity × rate × days (e.g. 50 chairs × Rs. 12 × 3 days = Rs. 1,800).
* The item line shows "50 pcs × Rs. 12.00 × 3 days", and the PDF shows "For 3 days (rate per day)" under the item name.
* Existing quotations and invoices count as 1 day, so their totals do not change (database upgrade v2 → v3).

### How the money is calculated
* All money is stored as whole **paise** (`long`), never `float`/`double`. Quantities are stored in thousandths.
* **Revenue** = invoices issued in the period (not drafts, not cancelled), including GST charged. Quotations are never revenue.
* **Net profit** = revenue − expenses − purchases marked *Expense* or *Job material*. Purchases marked **Asset** (chairs, coolers, lights you keep) are money spent but **not** deducted from profit.
* **Cash flow** = payments received − expenses − amounts paid for purchases (counted on the purchase date).
* **Pending / receivable / payable** are today's balances, not limited to the period.
* Document numbers: `QT-2026-001`, `INV-2026-001`, `RCPT-2026-001`. Counters only move forward, so numbers are never reused.

---

## 3. Test checklist (do this once on your phone)

**Quotation → invoice → payment**
- [ ] Load sample data. Open the Milan Tower quotation: total **Rs. 36,150**. Tick the optional upgrade → **Rs. 51,150**; untick → 36,150.
- [ ] Share PDF to WhatsApp and Gmail; print preview; save to Downloads. Check the PDF looks right (logo, totals, "Page X of Y").
- [ ] Convert to invoice → invoice opens, status Unpaid.
- [ ] Record Rs. 20,000 UPI → *Partially paid*, balance 16,150. Record the same again → duplicate warning appears.
- [ ] Try Rs. 50,000 → refused (more than balance). Use *Full balance* → status *Paid*. Share the receipt.
- [ ] Delete one payment → invoice goes back to *Partially paid*.

**Reminders**
- [ ] Allow notifications when asked. Settings › *Check reminders now* → overdue sample invoice shows a notification. Tap it → invoice opens. Run again → **no duplicate**. Tap *Mark resolved* → it stops.
- [ ] Restart the phone; next morning the daily check still runs.

**Expenses, purchases, inventory**
- [ ] Add an expense with a receipt photo; view the photo; filter by category; pie chart updates.
- [ ] Add a purchase of 10 chairs as **Asset** → *Create new inventory item* → Inventory shows 10 available. Mark as Expense instead → profit changes in Reports, assets don't.
- [ ] Rent out more than available → refused.

**Reports**
- [ ] This FY: net profit = revenue − costs shown above it; cash flow lines add up.
- [ ] Export PDF (preview → share) and Export CSV (open in Excel/Sheets: names with commas stay in one cell).

**Backup / restore (do this before using real data!)**
- [ ] Back up now → save to Google Drive or Downloads.
- [ ] Delete the sample data, then Restore that file → confirm → app restarts with everything back, including photos and logo.
- [ ] *Undo last restore* brings back the state before the restore.

**Lock**
- [ ] Settings › PIN lock on → leave the app for longer than the timeout → PIN screen. Wrong PIN 5× → 30 s wait. Fingerprint works if enabled. Turning the PIN off asks for the current PIN.

---

## 4. Troubleshooting

| Problem | Fix |
|---|---|
| Gradle sync: *Could not resolve com.github.PhilJay:MPAndroidChart* | `settings.gradle.kts` must contain `maven { url = uri("https://jitpack.io") }` (it does). Check internet/proxy, then *File › Sync Project*. |
| *Unsupported class file major version* / JDK errors | Settings › Build Tools › Gradle › Gradle JDK = 17 or 21 (Android Studio's bundled *jbr*). |
| Build error *cannot find symbol BuildConfig* | `buildFeatures { buildConfig = true }` is in `app/build.gradle.kts`; do *Build › Clean Project* then *Rebuild*. |
| A layout or method name error on first build | Note the file + line from the *Build* window and fix it, or send it to me with the exact message — it will be a small typo-level fix. |
| App crashes on start after changing entities | Every change to an entity needs a new DB version + migration (see `Migrations.java`). Never use destructive migration with real data. |
| No reminder notifications | Settings shows if notifications are blocked → *Notification settings*. On Xiaomi/Oppo/Vivo/Realme also allow *Autostart* and set battery to *No restrictions* for the app. |
| WhatsApp share not offered | WhatsApp/WhatsApp Business must be installed; otherwise the normal share sheet opens. |
| Forgot the PIN | It cannot be recovered (by design). Clear app storage in Android Settings and restore your latest backup (backups do not contain the PIN). |
| Restore says *made by a newer version* | Install the latest app version first, then restore. |

---

## 5. Project structure

```
app/src/main/java/com/businessmanager/
  MainActivity, BusinessManagerApp        host activity (toolbar, bottom nav, FAB), app start (theme, lock, reminders)
  data/entity, dao, database              Room: 15 tables, schema v2 + hand-written migration 1→2
  data/repository                         business rules + validation + audit log, RepoResult, transactions
  data/model                              query result classes
  viewmodel/                              ListViewModel, RecordViewModel, screen ViewModels
  ui/dashboard, quotation, document, invoice, payment, customer, expense, purchase, settings, common
  reports/                                ReportsRepository, ReportData, ReportExport (PDF/CSV), ReportsFragment
  backup/                                 BackupManager (SAF zip backup/restore, safety copies, CSV export)
  notifications/                          ReminderPlanner (pure rules), ReminderWorker, scheduler, receiver
  pdf/                                    DocumentDataFactory → DocumentLayout (pure, tested) → AndroidPdfWriter
  security/                               AppLock, PinHasher (PBKDF2), LockActivity
  utils/                                  money, quantity, dates, bill calculator, CSV, attachments ...
app/schemas/                              Room schema JSON (needed for migration tests)
docs/phase-guides/                        notes from the earlier phases
```

Rules followed throughout: money in paise; database work only on the single background DB thread
(`AppExecutors`); every write in a transaction with an audit row; nothing is sent to WhatsApp/email without the user
pressing Send; quotations never count as revenue; statuses like *Overdue* are calculated, not stored.

## 6. Ideas for later
Customer statements (ledger PDF), GST-wise tax report (CGST/SGST split), recurring rental reminders, multi-user
sync, Hindi/Marathi translations (all text is already in `strings.xml`), and app shortcuts for "Record payment".
