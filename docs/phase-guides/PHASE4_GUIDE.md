# Business Manager Pro — Phase 4: Quotation Module

## What Phase 4 adds

| Screen | Features |
|---|---|
| **Quotations tab** | Search by number, customer or project. Status filters (All / Pending / Accepted / Rejected) and period filters (All time / This Month / Last Month / This FY). The count and total value appear at the top. **New quotation** button. |
| **Quotation builder** | **Customer:** choose one from the list, or **Add customer** without leaving the form. The new customer is selected automatically. |
| | **Details:** quotation date and *valid until* (defaults to 15 days), project/event, location and description. |
| | **Items:** unlimited items. Each has a name, description, quantity (up to 3 decimals), unit (pcs, sq. ft., ft., kg, hours, days, series, lot…) and rate, with a live amount preview. Items can be edited, moved up or down, and removed. |
| | **Charges:** discount, GST %, transport (**None / One way / Both ways ×2 / Custom**) and a named additional charge. |
| | **Live totals** as you type, with the grand total pinned at the bottom. |
| | Notes and terms, pre-filled with your default terms. A "Discard changes?" prompt protects unsaved work. |
| **Optional upgrades** | Added with **Add optional upgrade**. They're marked **OPTIONAL UPGRADE** and are **not included in the total** unless "Customer selected this upgrade" is ticked. You can tick or untick them later on the detail screen. |
| **Quotation detail** | Pending / Accepted / Rejected toggle. **Convert to invoice** (you pick the due date). An expired warning appears once the valid-until date has passed. Tap the customer name to open their profile. ⋮ menu: Edit, Duplicate, Save PDF to phone, Open in PDF app, Delete (with confirmation). |
| **PDF** | Professional A4 layout:<br>• logo, business details and GSTIN<br>• customer and project boxes<br>• bordered item table that continues across pages with a repeated header<br>• totals and amount in words (Indian system)<br>• separate **OPTIONAL UPGRADES** section, with the total *if all upgrades are chosen*<br>• terms, notes, payment details and a signature box<br>• **Page X of Y** footer |
| **PDF actions** | **Preview** inside the app, **WhatsApp** (opens the chat, you press send), **Gmail** (attachment plus the customer's email), **Share** (any app), **Print** (A4), **Save PDF** to any folder you choose |
| **Business profile** | ⋮ on the main toolbar → **Business profile**. Name, address, phone, email, GSTIN, a logo chosen with the Android Photo Picker (no storage permission needed), default quotation/invoice terms, and bank/UPI details |

A preview of the Milan Tower quotation PDF is attached as `milan-tower-quotation-preview.png`. It was rendered from the same layout code the app uses.

**Accounting reminders:**
- Quotations never count as revenue.
- Converting creates exactly one invoice. A second conversion is blocked, and so is editing or deleting a converted quotation.
- Invoice screens arrive in Phase 5. Until then, you can see a converted invoice in the customer's profile.

---

## Step 1 — Update and run

1. Close the project.
2. Replace the folder with the new zip.
3. Open it and sync Gradle. No new libraries are needed.
4. Press **Run ▶**.

No database change (still version 2).

## Step 2 — Set up your business profile

1. Tap **⋮ → Business profile** at the top right.
2. Enter your business name, address and phone.
3. Tap **Choose logo** and pick an image.
4. Add your default quotation terms, then tap **Save**.

## Step 3 — Test cases (Milan Tower)

| # | Do this | Expected |
|---|---|---|
| Q1 | Quotations tab | Empty state "No quotations yet" |
| Q2 | **New quotation**, then tap **Save** immediately | "Customer *" error. If you have no customers, you're offered **Add customer**. |
| Q3 | **Add customer** → `Milan Tower`, `9876543210` → Save | You return to the quotation form with Milan Tower already selected |
| Q4 | Add the 9 items from your brief using **Add item**: Kitchen setup 500 sq. ft. × 10 · Fans 5 × 200 · Chairs 50 × 15 · Coolers 4 × 2000 · LED Lights 15 × 200 · Carpet 2000 sq. ft. × 4 · Tables 12 × 200 · Ceiling Lighting 20 series × 250 · Transport (both ways) 1 lot × 3000 | Each dialog shows the live amount, e.g. "Amount: Rs. 5,000.00". The bottom bar shows **Rs. 36,150.00**. |
| Q5 | **Add optional upgrade** → `Circular-type lighting`, 1 lot × 15000, leave "Customer selected" unticked | It shows an **OPTIONAL UPGRADE** label. The total stays **Rs. 36,150.00**, and "Optional upgrades not included: Rs. 15,000.00" appears. |
| Q6 | Tick "Customer selected this upgrade" on that row | The total becomes **Rs. 51,150.00**. Untick it again to return to 36,150. |
| Q7 | Try quantity `abc`, then `1.2345`, then rate `-5` | A field error each time, and the dialog stays open |
| Q8 | Use ⋮ on a row → Move up / Move down / Remove | The order changes, and the total updates when a row is removed (add it back afterwards) |
| Q9 | Charges: discount `1000`, GST `18`, transport **Both ways** `1500`. Then clear them. | Totals: subtotal 36,150 − 1,000 = 35,150, GST 6,327, transport 3,000, **Rs. 44,477.00**. After clearing they return to 36,150. |
| Q10 | Press Back with changes | "Discard changes?" appears. Choose **Keep editing**, then **Save**. |
| Q11 | After saving | The detail screen opens as **QT-2026-001**, Pending, with 10 items and the totals |
| Q12 | **Preview PDF** | The A4 page renders in the app and matches the attached preview: logo, items, Rs. 36,150, the OPTIONAL UPGRADES section with "Grand Total if all upgrades are chosen: Rs. 51,150.00", amount in words, and Page 1 of 1 |
| Q13 | **WhatsApp** | WhatsApp opens with the PDF and a ready message. Nothing is sent until you choose a chat and press send. Without WhatsApp, the share sheet appears instead. |
| Q14 | **Gmail** | Gmail opens with the PDF attached, the subject "Quotation QT-2026-001" and the message |
| Q15 | **Print** | The Android print preview opens on A4 paper (you can choose "Save as PDF") |
| Q16 | ⋮ → **Save PDF to phone** | A folder picker opens. Save to Downloads, then open it in Files. |
| Q17 | Tick the upgrade on the detail screen | The total updates to Rs. 51,150, and the PDF now shows it as "Included in Grand Total". Untick it again. |
| Q18 | ⋮ → **Duplicate** | **QT-2026-002** opens, Pending, with the same items and today's date |
| Q19 | Delete QT-2026-002 | A confirmation appears, then it's gone from the list |
| Q20 | On QT-2026-001, tap **Accepted**, then **Convert to invoice** → choose a due date | The title becomes "Converted to INV-2026-001". The quotation shows **Invoiced**, and the status buttons, Edit and Delete are locked. |
| Q21 | Open Milan Tower's customer profile | History shows INV-2026-001 and QT-2026-001. Total business is Rs. 36,150 and Outstanding is Rs. 36,150. |
| Q22 | Dashboard (This Month) | Revenue is Rs. 36,150, with 1 quotation and 1 invoice this month. The quotation alone is never counted as revenue. |
| Q23 | Quotations tab filters: **Accepted**, **This Month**, then search `milan` | The list filters correctly. "No quotations match these filters" appears when nothing matches. |
| Q24 | Customer profile → ⋮ → **New quotation** | The builder opens with that customer already selected |
| Q25 | Rotate the emulator in the builder and the item dialog | Nothing typed is lost |
| Q26 | Unit tests (`app/src/test/java` → Run 'All Tests') | **30 passed**, including the PDF layout tests |
| Q27 | Device tests (`app/src/androidTest/java` → Run 'All Tests') | **16 passed**, including `PdfGenerationTest`, which writes a real A4 PDF and reads it back |

Reply **"Phase 4 works"**, or paste any error. If the PDF looks wrong on your phone, a screenshot of the preview helps.

---

## How the PDF works (for reference)

```
DocumentDataFactory   quotation + customer + profile  ->  DocumentData (all text, formatted)
DocumentLayout        DocumentData  ->  pages of draw instructions (pure Java, unit-tested)
AndroidPdfWriter      draw instructions  ->  real PDF file (Android PdfDocument, A4 595x842 pt)
PdfActions            preview / WhatsApp / Gmail / share / print / open
```

PDFs are written to the app's private cache (`cache/pdfs/QT-2026-001.pdf`). Other apps only get access through `FileProvider`, and only to that folder. Phase 5 reuses the same pipeline for invoices and receipts.

## New and changed files

```
pdf/  PdfStyle, PdfOp, PdfPage, TextMeasurer, DocumentData, DocumentLayout, DocumentDataFactory,
      AndroidPdfWriter, PdfFiles, PdfActions, PdfPrintAdapter, QuotationPdfService         NEW
ui/quotation/  QuotationListFragment (replaces the empty screen), QuotationEditFragment,
               QuotationItemDialog, QuotationDetailFragment                               NEW
ui/common/     PdfPreviewFragment, TotalsRenderer                                        NEW
ui/settings/   BusinessProfileFragment                                                   NEW
viewmodel/     QuotationListViewModel, QuotationEditorViewModel, QuotationDetailViewModel,
               BusinessProfileViewModel                                                  NEW
adapters/      QuotationAdapter, QuotationLineAdapter                                    NEW
utils/         QuantityUtils, TransportCalc, AmountInWords                               NEW
data/dao/InvoiceDao                 + observeByQuotationId
data/repository/QuotationRepository + setOptionalSelectedSync, observeConvertedInvoice
data/repository/SettingsRepository  + getSettingsSync
ui/customer/CustomerEditFragment    returns a new customer to the quotation form
ui/customer/CustomerDetailFragment  quotation rows open the quotation; ⋮ New quotation
MainActivity                        ⋮ Business profile
ui/common/QuickActionsBottomSheet   "Create quotation" opens the builder
AndroidManifest.xml                 FileProvider for sharing PDFs
res/xml/file_paths.xml              NEW
res/layout  fragment_quotation_list/edit/detail, item_quotation, item_quotation_line,
            dialog_quotation_item, layout_total_row, fragment_pdf_preview, item_pdf_page,
            fragment_business_profile                                                    NEW
res/menu    menu_quotation_detail NEW; menu_main_toolbar, menu_customer_detail CHANGED
res/navigation/nav_graph.xml        4 new destinations
test/  QuantityAndWordsTest, pdf/DocumentLayoutTest                                     NEW
androidTest/  pdf/PdfGenerationTest NEW; DatabaseCrudTest + toggleOptionalUpgrade
```

## Progress tracker

| Phase | Status |
|---|---|
| 1 Foundation | ✅ Delivered, waiting for your emulator confirmation |
| 2 Database | ✅ Delivered, waiting for your emulator confirmation |
| 3 Customers | ✅ Delivered, waiting for your emulator confirmation |
| 4 Quotations + PDF | ✅ Delivered, waiting for your emulator confirmation |
| 5 Invoices: list, create/edit, partial payments view, statuses, invoice PDF | **Next** |
| 6 Payments + receipts | Pending |
| 7 Notifications | Pending |
| 8 Expenses, purchases, inventory | Pending |
| 9 Profit & loss, reports | Pending |
| 10 Backup / restore | Pending |
| 11 UI polish, PIN/biometric lock | Pending |
| 12 Final testing | Pending |
