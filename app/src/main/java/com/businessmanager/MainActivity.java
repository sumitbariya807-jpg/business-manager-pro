package com.businessmanager;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;

import com.businessmanager.notifications.NotificationHelper;
import com.businessmanager.security.AppLock;
import com.businessmanager.security.LockActivity;
import com.businessmanager.ui.common.QuickActionsBottomSheet;
import com.businessmanager.ui.payment.PendingPaymentsFragment;
import com.businessmanager.utils.ThemeHelper;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Hosts the toolbar, bottom navigation and floating action button.
 * Screen logic lives in the fragments, not here.
 */
public class MainActivity extends AppCompatActivity {

    /** The five bottom-navigation tabs. Other screens (customers, forms) hide the bottom bar. */
    private static final Set<Integer> TOP_LEVEL = new HashSet<>(Arrays.asList(
            R.id.navigation_dashboard,
            R.id.navigation_quotations,
            R.id.navigation_invoices,
            R.id.navigation_expenses,
            R.id.navigation_reports));

    private NavController navController;
    private BottomNavigationView bottomNav;
    private FloatingActionButton fab;
    private ActivityResultLauncher<String> notificationPermission;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        notificationPermission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        // Push the toolbar below the status bar (Android 15 draws apps edge-to-edge).
        View appBar = findViewById(R.id.app_bar);
        ViewCompat.setOnApplyWindowInsetsListener(appBar, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, 0);
            return insets;
        });
        // When the bottom bar is hidden, keep content above the system navigation bar.
        View host = findViewById(R.id.nav_host_fragment);
        ViewCompat.setOnApplyWindowInsetsListener(host, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(0, 0, 0, bottomNav.getVisibility() == View.VISIBLE ? 0 : bars.bottom);
            return insets;
        });

        NavHostFragment navHostFragment = (NavHostFragment)
                getSupportFragmentManager().findFragmentById(R.id.nav_host_fragment);
        if (navHostFragment == null) {
            throw new IllegalStateException("NavHostFragment missing from activity_main.xml");
        }
        navController = navHostFragment.getNavController();

        AppBarConfiguration appBarConfiguration = new AppBarConfiguration.Builder(TOP_LEVEL).build();
        NavigationUI.setupActionBarWithNavController(this, navController, appBarConfiguration);

        bottomNav = findViewById(R.id.bottom_nav);
        NavigationUI.setupWithNavController(bottomNav, navController);

        fab = findViewById(R.id.fab_quick_actions);
        fab.setOnClickListener(v -> {
            if (getSupportFragmentManager().findFragmentByTag(QuickActionsBottomSheet.TAG) == null) {
                new QuickActionsBottomSheet().show(getSupportFragmentManager(), QuickActionsBottomSheet.TAG);
            }
        });

        navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
            boolean topLevel = isTopLevel(destination);
            bottomNav.setVisibility(topLevel ? View.VISIBLE : View.GONE);
            if (topLevel) fab.show(); else fab.hide();
            ViewCompat.requestApplyInsets(host);
            invalidateOptionsMenu();
        });

        if (savedInstanceState == null) {
            handleOpenIntent(getIntent());
            askNotificationPermissionOnce();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleOpenIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (AppLock.needsUnlock(this)) {
            startActivity(new Intent(this, LockActivity.class).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
        }
    }

    /** Opens the invoice or pending-payments screen when started from a reminder notification. */
    private void handleOpenIntent(Intent intent) {
        if (intent == null) return;
        long invoiceId = intent.getLongExtra(NotificationHelper.EXTRA_OPEN_INVOICE_ID, 0L);
        if (invoiceId > 0) {
            intent.removeExtra(NotificationHelper.EXTRA_OPEN_INVOICE_ID);
            Bundle b = new Bundle();
            b.putLong("invoiceId", invoiceId);
            navController.navigate(R.id.invoiceDetailFragment, b);
        } else if (intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_PENDING, false)) {
            intent.removeExtra(NotificationHelper.EXTRA_OPEN_PENDING);
            Bundle b = new Bundle();
            b.putInt(PendingPaymentsFragment.ARG_FILTER, PendingPaymentsFragment.ALL_PENDING);
            navController.navigate(R.id.pendingPaymentsFragment, b);
        }
    }

    /** Android 13+ needs permission for reminders. Asked once; can be changed later in Settings. */
    private void askNotificationPermissionOnce() {
        if (Build.VERSION.SDK_INT < 33) return;
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) return;
        SharedPreferences prefs = getSharedPreferences(ThemeHelper.PREFS, MODE_PRIVATE);
        if (prefs.getBoolean("asked_notifications", false)) return;
        prefs.edit().putBoolean("asked_notifications", true).apply();
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
    }

    /** Switches the bottom-navigation tab (used by dashboard cards). */
    public void selectTab(int menuId) {
        bottomNav.setSelectedItemId(menuId);
    }

    private static boolean isTopLevel(NavDestination destination) {
        return destination != null && TOP_LEVEL.contains(destination.getId());
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main_toolbar, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        boolean top = isTopLevel(navController.getCurrentDestination());
        for (int i = 0; i < menu.size(); i++) menu.getItem(i).setVisible(top);
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        int dest = id == R.id.action_customers ? R.id.customerListFragment
                : id == R.id.action_business_profile ? R.id.businessProfileFragment
                : id == R.id.action_pending_payments ? R.id.pendingPaymentsFragment
                : id == R.id.action_payments ? R.id.paymentListFragment
                : id == R.id.action_suppliers ? R.id.supplierListFragment
                : id == R.id.action_inventory ? R.id.inventoryFragment
                : id == R.id.action_settings ? R.id.settingsFragment
                : id == R.id.action_backup ? R.id.backupFragment : 0;
        if (dest != 0) {
            navController.navigate(dest);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /**
     * The toolbar back arrow goes through the normal back handling, so screens with unsaved
     * changes (e.g. the customer form) can ask "Discard changes?" first.
     */
    @Override
    public boolean onSupportNavigateUp() {
        if (!isTopLevel(navController.getCurrentDestination())) {
            getOnBackPressedDispatcher().onBackPressed();
            return true;
        }
        return navController.navigateUp() || super.onSupportNavigateUp();
    }
}
