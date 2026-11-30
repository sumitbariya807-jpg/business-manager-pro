# Business Manager Pro — Phase 3: Customer Management

## What Phase 3 adds

| Screen | Features |
|---|---|
| **Customer list** | Live search by name, phone or building/company. A "Show archived" switch. Each row shows outstanding balance in red, or "Settled". A count and total outstanding sit at the top. Add customer button. Proper empty states. |
| **Add / edit customer** | Name (required), phone, company/building, email, address and notes. Errors appear under each field. Duplicate phone numbers are blocked and the existing customer is named. A "Discard changes?" prompt protects unsaved work. Double-tapping Save can't save twice. |
| **Customer profile** | Call (opens the dialer) and WhatsApp (opens the chat only, nothing is sent). Live totals for business, received, outstanding and last transaction date. History, Quotations, Invoices and Payments tabs. Overdue invoices are shown in red with the number of days overdue. |
| **Archive / delete** | Delete is allowed only for customers with no records. Otherwise the app explains why and offers **Archive instead**. Archived customers keep all their history and can be restored. |

**How to get to it:**
- The **people icon** at the top right of the toolbar, on any of the 5 tabs.
- **+ → Add customer**.

Customer screens hide the bottom bar and the + button. Back (or the toolbar arrow) returns you.

No database change in this phase (still version 2), so no migration is needed.

---

## Step 1 — Update and run

1. Close the project in Android Studio.
2. Replace the folder with the new zip (same steps as Phase 2).
3. Open the project and sync Gradle.
4. Press **Run ▶**.

## Step 2 — Test cases

Start from an empty database. If you have sample data loaded, long-press the dashboard title and choose **Delete ALL business records**.

| # | Do this | You should see |
|---|---|---|
| C1 | Tap the people icon in the toolbar | "Customers" screen. Empty state reads "No customers yet". Bottom bar and + are hidden. |
| C2 | Tap **Add customer** and tap **Save** with nothing typed | "Customer name is required" under the name field. Nothing is saved. |
| C3 | Name `Milan Tower`, phone `12345`, then Save | "Phone number must have 10 to 13 digits" |
| C4 | Phone `98765 43210`, building `Milan Tower Society`, email `milan@tower` | Email error. Fix it to `milan@tower.in`, then Save. |
| C5 | After saving | Toast "Customer saved". The **profile opens**, titled Milan Tower, with phone `9876543210` (spaces removed). All totals are Rs. 0.00 and Last transaction says "None yet". |
| C6 | Press Back | Customer list with 1 row, showing "Settled" and the summary "1 customers · Rs. 0.00 outstanding" |
| C7 | Add `Rahul Patel` with phone `9876543210` | "Phone number already belongs to Milan Tower". The form stays open. |
| C8 | Change the phone to `9123456780` and save, then search `milan`, `91234` and `society` in turn | Each search finds the right customer. Searching `xyz` shows *No customers match "xyz"*. |
| C9 | Open Milan Tower, tap **Edit**, change the notes, then press Back without saving | "Discard changes?" appears. **Keep editing** stays on the form, **Discard** leaves. |
| C10 | Edit again, rotate the emulator while typing, then Save | The typed text survives rotation, and the profile shows the new notes |
| C11 | On the profile, tap **Call** | The phone dialer opens with the number filled in (it doesn't call) |
| C12 | Tap **WhatsApp** | WhatsApp, or a browser at wa.me, opens a chat with +91 98765 43210. Nothing is sent. |
| C13 | ⋮ menu → **Delete** → Delete | Rahul Patel (no records) is deleted and you return to the list |
| C14 | Load sample data (long-press the dashboard title), then open **Milan Tower (SAMPLE)** | Total business Rs. 36,150 · Received Rs. 30,000 · **Outstanding Rs. 6,150 (red)**. History lists RCPT-2026-002, RCPT-2026-001, INV-2026-001 and QT-2026-001, newest first. |
| C15 | Tap the **Invoices** / **Payments** / **Quotations** chips | Each shows only that type. INV-2026-001 shows a "Partially paid" amber pill and "Balance Rs. 6,150.00". |
| C16 | Open **Shree Ganesh Mandal (SAMPLE)** | INV-2026-002 has a **red "Overdue 25d"** pill, and Outstanding is Rs. 50,000 |
| C17 | On Milan Tower, ⋮ → **Delete** | "Can't delete this customer" with **Archive instead**. Tap it to see the "Customer archived" toast and an "Archived" label. |
| C18 | Back to the list | Milan Tower is hidden. Turn on **Show archived** and it appears, faded, at the bottom. |
| C19 | Open it, then ⋮ → **Restore from archive** | Toast "Customer restored" |
| C20 | Dashboard → **+** → **Add customer** | The add-customer form opens directly |
| C21 | Unit tests (`app/src/test/java` → Run 'All Tests') | **23 passed** |
| C22 | Device tests (`app/src/androidTest/java` → Run 'All Tests') | **13 passed**, including the new `customerSearchAndArchive` |

Tapping a quotation, invoice or payment row on the profile shows *"… opens in Phase 4/5/6"*. Those detail screens come in their own phases.

Reply **"Phase 3 works"**, or paste any error from **Build** or **Logcat**. If a screen looks wrong, a screenshot helps.

---

## New and changed files

```
res/layout/fragment_customer_list.xml          NEW
res/layout/item_customer.xml                   NEW
res/layout/fragment_customer_edit.xml          NEW
res/layout/fragment_customer_detail.xml        NEW
res/layout/item_transaction.xml                NEW
res/menu/menu_customer_detail.xml              NEW
res/menu/menu_main_toolbar.xml                 NEW  (people icon)
res/navigation/nav_graph.xml                   CHANGED (3 customer destinations)
res/values/strings.xml                         CHANGED (customer strings)
res/values/colors_status.xml (+ values-night)  NEW  (status pill colours)
res/drawable/ic_search, ic_phone, ic_chat, ic_edit, ic_archive, ic_delete, ic_people,
             bg_avatar, bg_status_pill         NEW

MainActivity.java                              CHANGED (toolbar Customers icon; bottom bar + FAB hidden
                                                        off the main tabs; Up arrow respects "Discard?")
ui/customer/CustomerListFragment.java          NEW
ui/customer/CustomerEditFragment.java          NEW
ui/customer/CustomerDetailFragment.java        NEW
ui/common/QuickActionsBottomSheet.java         CHANGED (Add customer opens the form)
ui/common/SingleEvent.java, StatusStyle.java   NEW
adapters/CustomerAdapter.java                  NEW
adapters/TransactionAdapter.java               NEW
viewmodel/CustomerListViewModel.java           NEW
viewmodel/CustomerEditViewModel.java           NEW
viewmodel/CustomerDetailViewModel.java         NEW
data/model/HistoryItem.java                    NEW
data/model/CustomerSummary.java                CHANGED (isArchived)
data/dao/CustomerDao.java                      CHANGED (archived filter, live single-customer totals)
data/repository/CustomerRepository.java        CHANGED (uses CustomerValidator; getSync, searchSync)
utils/CustomerValidator.java, PhoneUtils.java, Formatters.java   NEW
test/.../CustomerHelpersTest.java              NEW
androidTest/.../DatabaseCrudTest.java          CHANGED (+ customerSearchAndArchive)
```

## Progress tracker

| Phase | Status |
|---|---|
| 1 Foundation | ✅ Delivered, waiting for your emulator confirmation |
| 2 Database | ✅ Delivered, waiting for your emulator confirmation |
| 3 Customers | ✅ Delivered, waiting for your emulator confirmation |
| 4 Quotations: builder with item rows, optional upgrades, transport, PDF, share | **Next** |
| 5 Invoices | Pending |
| 6 Payments | Pending |
| 7 Notifications | Pending |
| 8 Expenses, purchases, inventory | Pending |
| 9 Profit & loss, reports | Pending |
| 10 Backup / restore | Pending |
| 11 UI polish, PIN/biometric lock | Pending |
| 12 Final testing | Pending |
