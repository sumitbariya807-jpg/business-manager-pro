# Business Manager Pro — Phase 2: Database

## What Phase 2 adds

- **15 database tables**: the 14 from your brief plus an **audit log**. Database version 1 becomes version 2.
- **A safe 1 → 2 migration.** If Phase 1 is already installed on your emulator, it upgrades without losing data. Your business name moves into the new Business Profile.
- **13 DAOs** with 81 SQL queries. All of them were checked against the real schema.
- **10 repositories** containing every financial rule, each change saved in a single database transaction.
- **A real dashboard.** Every tile is now a database total, not a fixed 0.
- **Sample data**, which loads only in debug builds and only into an empty database.
- **Tests**: 20 local unit tests plus 12 on-device database tests, including a migration test.

### Accounting rules now enforced in code

| Rule from your brief | How it's enforced |
|---|---|
| Never use floating point for money | Every amount is a `long` in paise. Quantities are stored ×1000, so 2.5 kg is stored as 2500. |
| Grand Total = Subtotal − Discount + Tax + charges | `BillCalculator` is the only place totals are calculated. Totals typed in the UI are always recalculated. |
| Optional upgrade not in the total unless selected | `is_optional` / `is_selected` per item. Unselected upgrades are summed separately (`optional_unselected_paise`). |
| Quotations are not revenue | Revenue queries read **invoices only** (excluding Draft and Cancelled). |
| Never double-count a converted quotation | A **unique index** on `invoices.quotation_id` lets each quotation become at most one invoice, and the repository refuses a second conversion |
| Remaining = Total − Payments | The paid amount is re-summed from the payments table inside every payment transaction |
| Status updates automatically | `InvoiceStatusCalculator`. **Overdue is never stored.** It's worked out from the due date, so it's always current. |
| Prevent duplicate payments | Same customer + date + amount, or a reused UPI/cheque reference, triggers a "Record anyway?" warning. Payments larger than the balance are refused. |
| Prevent duplicate invoices and numbers | Unique number indexes, and counters that only ever increase (`QT-2026-001`, `INV-2026-001`, `RCPT-2026-001`) |
| Equipment purchase is not automatically an expense | Every purchase is marked **ASSET**, **EXPENSE** or **JOB_MATERIAL**. Only EXPENSE and JOB_MATERIAL reduce profit. ASSET purchases can add to inventory stock. |
| No silent loss of records | Customers with invoices can't be deleted (archive them instead). Issued invoices can't be deleted (cancel them instead). Invoices with payments can't be cancelled. |
| Audit trail | Every create, edit, delete, status change and payment writes a row to `audit_log` |
| No duplicate notifications | A unique (invoice, reminder type, day) index on `reminders` |

---

## Step 1 — Update the project

**Option A (simplest):** close the project in Android Studio (**File → Close Project**), delete or rename the old `C:\Projects\BusinessManagerPro` folder, unzip the new zip to the same place, and open it with **File → Open**.

**Option B:** unzip over the old folder and choose **Replace all** when Windows asks.

Then click the **elephant "Sync Project with Gradle Files"** icon.

No new libraries need downloading, except `androidx.test:core`, which the tests use.

## Step 2 — Build and run

Press **Run ▶**.
- **If Phase 1 was installed:** the app upgrades the database. If anything were wrong, Room would stop with *"Migration didn't properly handle…"*. If you see that, send me the full text.
- **Fresh install:** the database is created directly at version 2.

You should see the same dashboard as Phase 1, still showing **Rs. 0.00** and empty lists, because no records exist yet.

## Step 3 — Load sample data (debug builds only)

**Long-press the "Financial overview" title** on the dashboard, then tap **Load sample data**.

All sample customers end in "(SAMPLE)". The toast should say *"Sample data loaded: 3 customers, 2 quotations, 2 invoices, 2 payments, 3 expenses, 2 purchases, 1 inventory item."*

### What the sample data contains

| Record | Details |
|---|---|
| Milan Tower quotation | Your exact items, **Rs. 36,150**, plus the Rs. 15,000 circular lighting upgrade (not selected), dated 16 days ago |
| Converted to invoice | Rs. 36,150, then paid **Rs. 20,000 (UPI) + Rs. 10,000 (cash)**, leaving **Rs. 6,150** remaining. Due in 5 days. |
| Ganesh Mandal invoice | **Rs. 50,000**, nothing paid, due 25 days ago, so it's **overdue** |
| Wedding quotation | Pending, Rs. 47,000 after a Rs. 1,000 discount |
| Expenses | Diesel Rs. 1,800 · Labour Rs. 4,500 · Tempo Rs. 2,500 |
| Purchases | 20 chairs at Rs. 450 = Rs. 9,000 (**ASSET**, added to inventory, Rs. 4,000 still payable) · cable ties Rs. 300 (**EXPENSE**) |

### Expected dashboard values (loading on 16 Nov 2026)

| Tile | **This Month** | **This Financial Year** |
|---|---:|---:|
| Total Revenue | Rs. 36,150.00 | Rs. 86,150.00 |
| Payments Received | Rs. 30,000.00 | Rs. 30,000.00 |
| Pending Payments | Rs. 56,150.00 | Rs. 56,150.00 |
| Total Expenses | Rs. 8,800.00 | Rs. 8,800.00 |
| Total Purchases | Rs. 9,300.00 | Rs. 9,300.00 |
| Net Profit | **Rs. 27,050.00** | **Rs. 77,050.00** |
| Counts (quotations / invoices / pending / overdue) | 1 / 1 / 2 / 1 | 1 / 1 / 2 / 1 |

**Why Net Profit is Rs. 27,050 and not Rs. 18,050:** the Rs. 9,000 of chairs are an **asset**. You keep them and rent them out again, so they aren't a one-time cost. Only the Rs. 300 of cable ties is charged against profit:

36,150 − 8,800 − 300 = **27,050**

"Pending Payments" is always the amount owed **today**, whichever filter is selected.

Also check:
- The chart shows **income (green) vs costs (navy)** for 6 months.
- Recent payments shows 2 Milan Tower rows. Recent expenses shows 3 rows, and recent purchases shows 2.
- Top customers lists Milan Tower (and, under This Financial Year, Ganesh Mandal with Rs. 50,000 at the top).

To start clean again, long-press the title, choose **Delete ALL business records**, and confirm. Everything returns to Rs. 0.00. Your settings and business profile are kept.

## Step 4 — Test cases

| # | Test | Expected |
|---|---|---|
| T1 | Build and run | No errors. Dashboard shows Rs. 0.00. |
| T2 | Load sample data | The toast above appears, and the tiles match the table above |
| T3 | Tap **Load sample data** a second time | "Customers already exist…". Nothing is duplicated. |
| T4 | **App Inspection → Database Inspector** | 15 tables plus `room_master_table`. `audit_log` has rows. `invoices` shows `INV-2026-001` with `amount_paid_paise` = 3000000. |
| T5 | Rotate, switch tabs, come back | Values unchanged |
| T6 | Delete ALL business records | Back to Rs. 0.00 |
| T7 | Unit tests: right-click `app/src/test/java` → **Run 'All Tests'** | **20 passed** |
| T8 | Device tests: start the emulator, right-click `app/src/androidTest/java` → **Run 'All Tests'** | **12 passed**: `DatabaseCrudTest` (11) and `MigrationTest` (1) |

### What the device tests prove

- **The Milan Tower quotation** comes to Rs. 36,150, or Rs. 51,150 with the upgrade selected. It gets the number `QT-2026-001`.
- **Converting it** produces an invoice of Rs. 36,150 with 9 items (the unselected upgrade is left out). A second conversion is refused, and the converted quotation can't be deleted or edited.
- **The Rs. 50,000 invoice from your brief** works correctly:
  - Rs. 20,000 then Rs. 10,000 paid leaves Rs. 20,000.
  - A duplicate payment is flagged.
  - A payment larger than the balance is refused.
  - Paying the rest makes it **Paid**.
  - Deleting a payment returns it to **Partially Paid**.
- **A customer with invoices** can't be deleted.
- **A reminder** can't be created twice for the same invoice and day.
- **Dashboard totals** from the sample data equal the hand-calculated values above.
- **Inventory** can't rent out more stock than is available.
- **Upgrading from version 1** keeps your settings and business name.

Once T1–T8 pass, reply **"Phase 2 works"**. If something fails, paste the red error from the **Build**, **Run** or **Logcat** window. For a failing test, paste the test name and its "Expected… but was…" line.

---

## New and changed files

```
app/build.gradle.kts                          CHANGED  (test schemas, test-core, version 2)
gradle/libs.versions.toml                     CHANGED  (androidx.test:core)
app/schemas/.../AppDatabase/1.json            NEW      (v1 schema for the migration test; v2.json is
                                                        generated automatically when you build)
data/entity/   15 entities + 10 enums         NEW/CHANGED (AppSettings gained v2 columns)
data/dao/      13 DAOs                        NEW/CHANGED
data/model/    CustomerSummary, InvoiceListItem, QuotationListItem, PaymentListItem,
               CategoryTotal, CustomerAmount, QuotationWithItems, InvoiceWithItems   NEW
data/database/AppDatabase.java                CHANGED  (version 2, all DAOs)
data/database/Migrations.java                 CHANGED  (MIGRATION_1_2)
data/repository/  Customer, Supplier, Quotation, Invoice, Payment, Expense, Purchase,
                  Inventory, Reminder, Settings, Dashboard (+ Base, RepoResult,
                  BusinessException, NumberGenerator, AppDatabaseDefaults)        NEW/CHANGED
data/DevDataSeeder.java                       NEW      (debug-only sample data)
utils/BillCalculator.java                     NEW
utils/InvoiceStatusCalculator.java            NEW
utils/DocumentNumbers.java                    NEW
utils/StockCalculator.java                    NEW
utils/AppExecutors.java                       CHANGED  (run on background → result on main thread)
utils/DateRange.java                          CHANGED  (epoch-day helpers)
viewmodel/DashboardViewModel.java             CHANGED  (business profile, debug tools)
ui/dashboard/DashboardFragment.java           CHANGED  (business name from profile, long-press tools)
app/src/test/...  BillCalculatorTest, InvoiceStatusCalculatorTest, StockCalculatorTest   NEW
app/src/androidTest/...  DatabaseCrudTest, MigrationTest                                 NEW
```

**Design notes:**
- **Dates** (quotation, invoice, due and payment dates) are stored as **epoch days** (`LocalDate.toEpochDay()`). This avoids time-zone bugs, so a payment entered at 11:59 PM can't slip into the next day.
- **Customer totals** (invoiced, received, outstanding) are always calculated live. They're never stored, so they can't drift.
- **Repository methods ending in `Sync`** must run in the background. ViewModels call them through `AppExecutors.run(...)`, which returns the result on the UI thread.

## Troubleshooting

| Error | Fix |
|---|---|
| `Migration didn't properly handle: <table>` | Send me the full message. It lists "Expected" and "Found" columns. |
| `Schema export directory is not provided` | Make sure `app/build.gradle.kts` was replaced (it contains `room.schemaLocation`) |
| `MigrationTest`: `Cannot find the schema file in the assets folder` | Run **Build → Rebuild Project** once, so Room writes `2.json`, then run the test again |
| A test fails with "payment date cannot be in the future" | Your emulator's clock is set before 16 Nov 2026. Fix the date in the emulator's Settings. |

## Progress tracker

| Phase | Status |
|---|---|
| 1 Foundation | ✅ Delivered, waiting for your emulator confirmation |
| 2 Database | ✅ Delivered, waiting for your emulator confirmation |
| 3 Customers | ✅ Delivered — see PHASE3_GUIDE.md |
| 4 Quotations + PDF | Pending (rules and calculator already in place) |
| 5 Invoices | Pending (conversion and status logic already in place) |
| 6 Payments | Pending (recording, duplicate checks and receipts numbering in place) |
| 7 Notifications | Pending (reminder de-duplication in place) |
| 8 Expenses, purchases, inventory | Pending |
| 9 Profit & loss, reports | Pending |
| 10 Backup / restore | Pending |
| 11 UI polish, PIN/biometric lock | Pending |
| 12 Final testing | Pending |
