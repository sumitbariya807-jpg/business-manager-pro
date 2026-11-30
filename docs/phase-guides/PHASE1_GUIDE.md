# Business Manager Pro — Phase 1: Project Foundation

## What Phase 1 builds

- An Android Studio project in **Java + XML**, package `com.businessmanager`, min SDK 26, target SDK 35
- **All the libraries** the 12 phases need are already added (Room, Navigation, Lifecycle, WorkManager, MPAndroidChart, Biometric, Material 3), so later phases don't need any Gradle changes
- **Room database** (`business_manager.db`, schema v1) with the `app_settings` table. A default row is created on first launch.
- **MVVM wiring**: Fragment → ViewModel → Repository → Room
- **Main screen**: navy toolbar, bottom navigation with 5 tabs, green **+** button that opens 6 quick actions
- **Dashboard**: 7 date filters (including Indian FY and a custom range picker), 6 money tiles (Net Profit turns into a red **Net Loss** when costs are higher than revenue), 4 activity counts, the income-vs-expenses chart, and 4 recent/top lists, each with a real empty state
- **Money engine**: all amounts are stored as `long` paise, never float. Amounts use Indian grouping (`Rs. 1,23,456.00`).
- **Unit tests**, including your Milan Tower quotation (Rs. 36,150, or Rs. 51,150 with the optional upgrade)
- **Light theme** by default, with dark-mode colours ready

**About Rs. 0.00 on the dashboard:** every tile shows Rs. 0.00 right now, and that's correct. The invoice, payment, expense and purchase tables don't exist until Phase 2. The numbers aren't dummy values. They're the true totals of an empty business. In Phase 2 each total becomes a database `SUM()` query in `DashboardRepository.java`.

---

## Step 1 — Requirements (one-time)

1. Install a recent **Android Studio** (2025 or newer) on Windows.
2. In Android Studio, go to **Tools → SDK Manager**:
   - Under **SDK Platforms**, tick **Android 15 (API 35)**.
   - Under **SDK Tools**, tick **Android SDK Build-Tools** and **Android Emulator**.
   - Click **Apply**.
3. Create an emulator: **Tools → Device Manager → + → Create Virtual Device → Pixel 7 → API 35 image → Finish**.

## Step 2 — Open the project

1. Unzip `BusinessManagerPro.zip` to a short path without spaces, for example `C:\Projects\BusinessManagerPro`.
   (Long Windows paths can break Gradle builds.)
2. In Android Studio, choose **File → Open**, pick the `BusinessManagerPro` folder (the one that contains `settings.gradle.kts`), and click **OK**. If asked, choose **Trust Project**.
3. Gradle sync starts automatically. The first sync downloads Gradle 8.14.3 and the libraries. It needs internet and takes 3–10 minutes.
   - If it doesn't start, click the **elephant icon "Sync Project with Gradle Files"** at the top right.
4. If Android Studio says *"SDK location not found"*, open **File → Project Structure → SDK Location**, choose your Android SDK (usually `C:\Users\<you>\AppData\Local\Android\Sdk`), and sync again.
5. If Android Studio offers an **"AGP Upgrade Assistant"**, you can safely click **Remind me later**. The project uses AGP 8.11.1. Upgrading is optional.

## Step 3 — Run

1. In the device dropdown on the toolbar, pick your emulator.
2. Click the green **Run ▶** button (or press `Shift+F10`).
3. The first build takes 1–3 minutes.

## Step 4 — What you should see

| Where | Expected |
|---|---|
| Top bar | Navy bar titled **Dashboard** |
| Header | "Financial overview", then "Showing: This Month (01 Nov 2026 – 30 Nov 2026)" with the current month |
| Filters | A scrollable chip row with **This Month** selected |
| Tiles | Total Revenue, Payments Received, Pending Payments, Total Expenses, Total Purchases and Net Profit, all **Rs. 0.00** |
| Counts | Quotations this month, Invoices this month, Pending invoices and Overdue payments, all **0** |
| Chart | "No income or expense records yet" |
| Lists | Grey helper text under each of the 4 sections |
| Bottom bar | Dashboard · Quotations · Invoices · Expenses · Reports |
| **+** button | Green, bottom right, opens the **Quick actions** sheet |

## Step 5 — Test cases (please check each one)

| # | Action | Expected result |
|---|---|---|
| T1 | Launch the app | The dashboard appears with no crash |
| T2 | Tap **This Financial Year** | Period reads `FY 2026-27 (01 Apr 2026 – 31 Mar 2027)` |
| T3 | Tap **Today**, **This Week**, **Last Month** and **This Calendar Year** in turn | The period text updates correctly each time |
| T4 | Tap **Custom Range**, pick 1–10 Nov, then tap Save | Period reads `Custom Range (01 Nov 2026 – 10 Nov 2026)` |
| T5 | Tap **Custom Range**, then cancel | The previously selected chip becomes selected again |
| T6 | Rotate the emulator (Ctrl+← / Ctrl+→) | The selected filter is kept, with no crash |
| T7 | Tap each bottom tab | Each module shows its empty state and the toolbar title changes |
| T8 | Tap **+**, then **Create quotation** | Toast: "Create quotation is built in Phase 4" |
| T9 | Turn on dark mode in emulator Settings → Display. (In Phase 1 the app is set to Light. Phase 14's Theme setting switches it.) | The app stays light, as configured |
| T10 | Right-click `app/src/test/java/com/businessmanager/utils`, then choose **Run 'Tests in utils'** | **8 tests pass**, including `milanTowerQuotationTotalIs36150` |
| T11 | **View → Tool Windows → App Inspection → Database Inspector** while the app runs | `business_manager.db` contains the `app_settings` table with 1 row (QT / INV prefixes, month 4) |

Once T1–T11 pass, reply **"Phase 1 works"**. If anything fails, paste the full red error text from the **Build** or **Logcat** window.

---

## File map (where everything lives)

```
BusinessManagerPro/
├── settings.gradle.kts              ← repositories (incl. JitPack for charts)
├── build.gradle.kts                 ← top-level build file
├── gradle/libs.versions.toml        ← ALL library versions in one place
├── gradle/wrapper/                  ← Gradle 8.14.3 wrapper
└── app/
    ├── build.gradle.kts             ← SDK versions, Room schema export, dependencies
    ├── schemas/                     ← Room writes schema JSON here (needed for migrations)
    └── src/
        ├── main/AndroidManifest.xml
        ├── main/java/com/businessmanager/
        │   ├── BusinessManagerApp.java        ← applies theme at startup
        │   ├── MainActivity.java              ← toolbar + bottom nav + FAB only
        │   ├── data/
        │   │   ├── database/AppDatabase.java  ← Room DB (version 1)
        │   │   ├── database/Migrations.java   ← schema migrations (empty in v1)
        │   │   ├── entity/AppSettings.java
        │   │   ├── dao/AppSettingsDao.java
        │   │   ├── model/DashboardSummary.java, RecentItem.java, MonthlyPoint.java
        │   │   └── repository/DashboardRepository.java, SettingsRepository.java
        │   ├── viewmodel/DashboardViewModel.java
        │   ├── ui/dashboard/DashboardFragment.java
        │   ├── ui/common/ModuleEmptyFragment.java, QuickActionsBottomSheet.java
        │   ├── ui/quotation|invoice|expense|reports/…Fragment.java
        │   ├── ui/customer|payment|purchase|settings/   (reserved)
        │   ├── notifications/ pdf/ adapters/ backup/    (reserved)
        │   └── utils/MoneyUtils.java, DateRange.java, DateRangeUtils.java,
        │             AppExecutors.java, ThemeHelper.java
        ├── main/res/
        │   ├── layout/   activity_main, fragment_dashboard, layout_stat_card,
        │   │             layout_count_tile, layout_list_row, layout_empty_text,
        │   │             fragment_module_empty, bottom_sheet_quick_actions, item_quick_action
        │   ├── menu/bottom_nav_menu.xml
        │   ├── navigation/nav_graph.xml
        │   ├── drawable/ (vector icons + launcher icon)
        │   ├── mipmap-anydpi-v26/ (adaptive launcher icon)
        │   ├── values/  colors, themes, strings, dimens
        │   └── values-night/ colors, themes (dark mode)
        └── test/java/com/businessmanager/utils/MoneyUtilsTest.java, DateRangeUtilsTest.java
```

## How the important pieces work

- **Money in paise (`MoneyUtils`).** `Rs. 36,150.00` is stored as `3615000`. Quantities are stored in thousandths, so 2.5 kg is `2500`, and `multiplyQuantity()` rounds to the nearest paisa. Floating-point numbers are never used for money.
- **Date filters (`DateRangeUtils`).** Each filter becomes a start/end date. Database queries use `startMillis()` and `endMillisExclusive()`, so a payment recorded at 11:59 PM on the last day is still counted.
- **MVVM data flow.** `DashboardFragment` → `DashboardViewModel.selectFilter()` → `DashboardRepository.loadSummary(range)` runs on a background thread → `LiveData` → the fragment redraws. Rotating the screen keeps the ViewModel, so the state is preserved.
- **Room safety.** `AppDatabase` deliberately does **not** use `fallbackToDestructiveMigration()`. Every schema change in later phases bumps the version and adds a migration in `Migrations.java`, so your financial data is never wiped.
- **`allowBackup="false"`.** Business data isn't silently copied by Android's auto-backup. Phase 10 adds a backup that you control.

## Troubleshooting

| Error | Fix |
|---|---|
| `Could not resolve com.github.PhilJay:MPAndroidChart` | Check that your internet is working and that `settings.gradle.kts` contains the `jitpack.io` line, then sync again |
| `SDK location not found` | See Step 2.4 |
| `Failed to find target android-35` | Install Android 15 (API 35) in the SDK Manager |
| `Unsupported class file major version` | **File → Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK**, then choose **jbr-17** or **jbr-21** (Android Studio's bundled JDK) |
| Build fails with a very long path | Move the project to `C:\Projects\BusinessManagerPro` |

## Progress tracker

| Phase | Status |
|---|---|
| 1 Foundation | ✅ Code delivered, waiting for your emulator confirmation |
| 2 Database | ✅ Delivered — see PHASE2_GUIDE.md |
| 3 Customers | Pending |
| 4 Quotations + PDF | Pending |
| 5 Invoices | Pending |
| 6 Payments | Pending |
| 7 Notifications | Pending |
| 8 Expenses, purchases, inventory | Pending |
| 9 Profit & loss, reports | Pending |
| 10 Backup / restore | Pending |
| 11 UI polish, PIN/biometric lock | Pending |
| 12 Final testing | Pending |
