package com.businessmanager.ui.settings;

import android.app.Application;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.businessmanager.BuildConfig;
import com.businessmanager.R;
import com.businessmanager.data.entity.AppSettings;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.data.repository.SettingsRepository;
import com.businessmanager.notifications.NotificationHelper;
import com.businessmanager.notifications.ReminderScheduler;
import com.businessmanager.security.AppLock;
import com.businessmanager.security.PinHasher;
import com.businessmanager.ui.common.BaseFormFragment;
import com.businessmanager.ui.common.ChipHelper;
import com.businessmanager.ui.common.Dropdowns;
import com.businessmanager.utils.AppExecutors;
import com.businessmanager.utils.DocumentNumbers;
import com.businessmanager.utils.QuantityUtils;
import com.businessmanager.utils.ThemeHelper;
import com.businessmanager.viewmodel.RecordViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * App settings: theme, document number prefixes, default GST, reminder rules, app lock.
 * Theme and app lock apply immediately; the rest is saved with the Save button.
 */
public class SettingsFragment extends BaseFormFragment {

    private static final String[] THEMES = {ThemeHelper.THEME_LIGHT, ThemeHelper.THEME_DARK, ThemeHelper.THEME_SYSTEM};

    private RecordViewModel vm;
    private SettingsRepository repo;
    private Application app;
    private AppSettings loaded;

    private TextInputLayout tilQt, tilInv, tilRcpt, tilTax, tilDays, tilLong;
    private TextInputEditText etQt, etInv, etRcpt, etTax, etDays, etLong;
    private MaterialSwitch swDue, swDaily, swWeekly, swPin, swBio;
    private TextView tvPreview, tvNotif;
    private MaterialAutoCompleteTextView acTimeout;
    private MaterialButton btnSave, btnChangePin;
    /** True while code (not the user) changes a switch. */
    private boolean settingSwitch;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(v, savedInstanceState);
        app = requireActivity().getApplication();
        repo = new SettingsRepository(app);
        vm = new ViewModelProvider(this).get(RecordViewModel.class);

        tilQt = v.findViewById(R.id.til_quotation_prefix);
        tilInv = v.findViewById(R.id.til_invoice_prefix);
        tilRcpt = v.findViewById(R.id.til_receipt_prefix);
        tilTax = v.findViewById(R.id.til_tax);
        tilDays = v.findViewById(R.id.til_remind_days);
        tilLong = v.findViewById(R.id.til_long_pending);
        etQt = v.findViewById(R.id.et_quotation_prefix);
        etInv = v.findViewById(R.id.et_invoice_prefix);
        etRcpt = v.findViewById(R.id.et_receipt_prefix);
        etTax = v.findViewById(R.id.et_tax);
        etDays = v.findViewById(R.id.et_remind_days);
        etLong = v.findViewById(R.id.et_long_pending);
        swDue = v.findViewById(R.id.switch_due_date);
        swDaily = v.findViewById(R.id.switch_daily_overdue);
        swWeekly = v.findViewById(R.id.switch_weekly);
        swPin = v.findViewById(R.id.switch_pin);
        swBio = v.findViewById(R.id.switch_biometric);
        tvPreview = v.findViewById(R.id.tv_numbering_preview);
        tvNotif = v.findViewById(R.id.tv_notification_status);
        acTimeout = v.findViewById(R.id.ac_lock_timeout);
        btnSave = v.findViewById(R.id.btn_save);
        btnChangePin = v.findViewById(R.id.btn_change_pin);
        watch(etQt, etInv, etRcpt, etTax, etDays, etLong);
        for (MaterialSwitch s : new MaterialSwitch[]{swDue, swDaily, swWeekly}) {
            s.setOnCheckedChangeListener((b, c) -> markDirty());
        }
        android.text.TextWatcher preview = new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable s) { updatePreview(); }
        };
        etQt.addTextChangedListener(preview);
        etInv.addTextChangedListener(preview);
        etRcpt.addTextChangedListener(preview);

        // Theme: applies at once (the screen is recreated by Android).
        String theme = app.getSharedPreferences(ThemeHelper.PREFS, android.content.Context.MODE_PRIVATE)
                .getString(ThemeHelper.KEY_THEME, ThemeHelper.THEME_LIGHT);
        int themeIndex = 0;
        for (int i = 0; i < THEMES.length; i++) if (THEMES[i].equals(theme)) themeIndex = i;
        ChipGroup chipsTheme = v.findViewById(R.id.chips_theme);
        ChipHelper.setup(chipsTheme, new String[]{getString(R.string.theme_light), getString(R.string.theme_dark),
                getString(R.string.theme_system)}, themeIndex, i -> ThemeHelper.save(app, THEMES[i]));

        v.findViewById(R.id.btn_check_reminders).setOnClickListener(x -> {
            ReminderScheduler.runNow(app);
            Toast.makeText(requireContext(), R.string.reminders_checked, Toast.LENGTH_SHORT).show();
        });
        v.findViewById(R.id.btn_notification_settings).setOnClickListener(x -> {
            Intent i = new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, requireContext().getPackageName());
            try {
                startActivity(i);
            } catch (RuntimeException e) {
                Toast.makeText(requireContext(), R.string.no_app_for_action, Toast.LENGTH_SHORT).show();
            }
        });
        v.findViewById(R.id.btn_business_profile).setOnClickListener(x ->
                NavHostFragment.findNavController(this).navigate(R.id.businessProfileFragment));
        v.findViewById(R.id.btn_backup).setOnClickListener(x ->
                NavHostFragment.findNavController(this).navigate(R.id.backupFragment));
        ((TextView) v.findViewById(R.id.tv_about)).setText(getString(R.string.about_text, BuildConfig.VERSION_NAME));

        setupSecurity();
        btnSave.setOnClickListener(x -> save());

        vm.load(() -> repo.getSettingsSync());
        vm.<AppSettings>getRecord().observe(getViewLifecycleOwner(), this::onLoaded);
        vm.isBusy().observe(getViewLifecycleOwner(), b -> btnSave.setEnabled(!Boolean.TRUE.equals(b)));
        vm.getResults().observe(getViewLifecycleOwner(), e -> {
            RecordViewModel.Result r = e.getIfNotHandled();
            if (r == null) return;
            RepoResult<?> res = r.result;
            if (res.isOk()) {
                Toast.makeText(requireContext(), R.string.settings_saved, Toast.LENGTH_SHORT).show();
                ReminderScheduler.runNow(app); // apply new reminder rules today
                leave();
            } else {
                new MaterialAlertDialogBuilder(requireContext()).setMessage(res.message)
                        .setPositiveButton(android.R.string.ok, null).show();
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        tvNotif.setText(NotificationHelper.canNotify(requireContext()) ? R.string.notifications_on : R.string.notifications_off);
        tvNotif.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(),
                NotificationHelper.canNotify(requireContext()) ? R.color.bm_text_secondary : R.color.bm_negative));
        refreshSecurity();
    }

    private void onLoaded(AppSettings s) {
        loaded = s;
        if (s == null || vm.isFilled()) {
            updatePreview();
            return;
        }
        filling = true;
        etQt.setText(s.quotationPrefix);
        etInv.setText(s.invoicePrefix);
        etRcpt.setText(s.receiptPrefix);
        etTax.setText(QuantityUtils.formatPercentBp(s.defaultTaxRateBp));
        etDays.setText(String.valueOf(s.remindDaysBefore));
        etLong.setText(String.valueOf(s.longPendingDays));
        swDue.setChecked(s.remindOnDueDate);
        swDaily.setChecked(s.dailyOverdueReminders);
        swWeekly.setChecked(s.weeklyOverdueSummary);
        filling = false;
        vm.markFilled();
        updatePreview();
    }

    private void updatePreview() {
        if (loaded == null) return;
        int year = LocalDate.now().getYear();
        tvPreview.setText(getString(R.string.numbering_preview,
                DocumentNumbers.format(prefix(etQt, "QT"), year, loaded.nextQuotationSeq),
                DocumentNumbers.format(prefix(etInv, "INV"), year, loaded.nextInvoiceSeq),
                DocumentNumbers.format(prefix(etRcpt, "RCPT"), year, loaded.nextReceiptSeq)));
    }

    private static String prefix(TextInputEditText et, String fallback) {
        String s = text(et).toUpperCase(java.util.Locale.ENGLISH);
        return s.isEmpty() ? fallback : s;
    }

    private void save() {
        if (loaded == null) return;
        String qt = required(tilQt, etQt), inv = required(tilInv, etInv), rcpt = required(tilRcpt, etRcpt);
        Integer tax = parseInt(tilTax, etTax, true), days = parseInt(tilDays, etDays, false), lp = parseInt(tilLong, etLong, false);
        if (qt == null || inv == null || rcpt == null || tax == null || days == null || lp == null) return;
        for (String[] p : new String[][]{{qt}, {inv}, {rcpt}}) {
            if (!p[0].matches("[A-Za-z0-9]{1,8}")) {
                (p[0].equals(qt) ? tilQt : p[0].equals(inv) ? tilInv : tilRcpt).setError(getString(R.string.error_prefix));
                return;
            }
        }
        AppSettings s = loaded;
        s.quotationPrefix = qt.toUpperCase(java.util.Locale.ENGLISH);
        s.invoicePrefix = inv.toUpperCase(java.util.Locale.ENGLISH);
        s.receiptPrefix = rcpt.toUpperCase(java.util.Locale.ENGLISH);
        s.defaultTaxRateBp = tax;
        s.remindDaysBefore = days;
        s.longPendingDays = Math.max(1, lp);
        s.remindOnDueDate = swDue.isChecked();
        s.dailyOverdueReminders = swDaily.isChecked();
        s.weeklyOverdueSummary = swWeekly.isChecked();
        s.pinLockEnabled = AppLock.isEnabled(app);
        s.biometricEnabled = AppLock.isBiometricEnabled(app);
        vm.run("save", () -> repo.saveSettingsSync(s));
    }

    /** Whole number, or a percentage (with decimals) when {@code percent}; returns basis points then. */
    @Nullable
    private Integer parseInt(TextInputLayout til, TextInputEditText et, boolean percent) {
        til.setError(null);
        String s = text(et);
        try {
            if (s.isEmpty()) return 0;
            int value = percent ? QuantityUtils.parsePercentBp(s) : Integer.parseInt(s);
            if (value < 0) throw new NumberFormatException();
            return value;
        } catch (RuntimeException e) {
            til.setError(getString(R.string.error_invalid_number));
            return null;
        }
    }

    // ------------------------------------------------------------------ app lock

    private void setupSecurity() {
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < AppLock.TIMEOUTS.length; i++) idx.add(i);
        int[] labels = {R.string.lock_immediately, R.string.lock_30s, R.string.lock_1m, R.string.lock_5m};
        Dropdowns.bind(acTimeout, idx, i -> getString(labels[i]), i -> AppLock.setTimeoutSeconds(app, AppLock.TIMEOUTS[i]));
        int current = AppLock.getTimeoutSeconds(app);
        for (int i = 0; i < AppLock.TIMEOUTS.length; i++) {
            if (AppLock.TIMEOUTS[i] == current) acTimeout.setText(getString(labels[i]), false);
        }
        swPin.setOnCheckedChangeListener((b, checked) -> {
            if (settingSwitch) return;
            if (checked) newPinDialog();
            else confirmCurrentPin(() -> new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.disable_pin_title)
                    .setMessage(R.string.disable_pin_body)
                    .setNegativeButton(android.R.string.cancel, (d, w) -> refreshSecurity())
                    .setPositiveButton(R.string.turn_off, (d, w) -> {
                        AppLock.disable(app);
                        Toast.makeText(requireContext(), R.string.pin_removed, Toast.LENGTH_SHORT).show();
                        refreshSecurity();
                    })
                    .setOnCancelListener(d -> refreshSecurity())
                    .show());
        });
        swBio.setOnCheckedChangeListener((b, checked) -> {
            if (settingSwitch) return;
            if (checked && !AppLock.canUseBiometric(app)) {
                Toast.makeText(requireContext(), R.string.biometric_unavailable, Toast.LENGTH_LONG).show();
                refreshSecurity();
                return;
            }
            AppLock.setBiometricEnabled(app, checked);
        });
        btnChangePin.setOnClickListener(x -> confirmCurrentPin(this::newPinDialog));
    }

    private void refreshSecurity() {
        if (swPin == null) return;
        boolean on = AppLock.isEnabled(app);
        settingSwitch = true;
        swPin.setChecked(on);
        swBio.setChecked(on && AppLock.isBiometricEnabled(app));
        settingSwitch = false;
        swBio.setEnabled(on);
        acTimeout.setEnabled(on);
        btnChangePin.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    private void newPinDialog() {
        View d = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_pin, null, false);
        TextInputEditText p1 = d.findViewById(R.id.et_pin), p2 = d.findViewById(R.id.et_pin2);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.set_pin_title)
                .setView(d)
                .setNegativeButton(android.R.string.cancel, (x, w) -> refreshSecurity())
                .setOnCancelListener(x -> refreshSecurity())
                .setPositiveButton(R.string.save, (x, w) -> {
                    String a = text(p1), b = text(p2);
                    if (!PinHasher.isValidPin(a)) {
                        Toast.makeText(requireContext(), R.string.pin_invalid, Toast.LENGTH_LONG).show();
                        refreshSecurity();
                        return;
                    }
                    if (!a.equals(b)) {
                        Toast.makeText(requireContext(), R.string.pin_mismatch, Toast.LENGTH_LONG).show();
                        refreshSecurity();
                        return;
                    }
                    AppExecutors.run(() -> {
                        AppLock.setPin(app, a);
                        return true;
                    }, ok -> {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), R.string.pin_set, Toast.LENGTH_SHORT).show();
                        refreshSecurity();
                    });
                })
                .show();
    }

    /** Asks for the current PIN before it can be changed or turned off. */
    private void confirmCurrentPin(Runnable then) {
        if (!AppLock.isEnabled(app)) {
            then.run();
            return;
        }
        View d = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_pin, null, false);
        TextInputLayout til = d.findViewById(R.id.til_pin);
        til.setHint(getString(R.string.field_pin));
        d.findViewById(R.id.til_pin2).setVisibility(View.GONE);
        TextInputEditText p = d.findViewById(R.id.et_pin);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.unlock_title)
                .setView(d)
                .setNegativeButton(android.R.string.cancel, (x, w) -> refreshSecurity())
                .setOnCancelListener(x -> refreshSecurity())
                .setPositiveButton(R.string.unlock, (x, w) -> {
                    String pin = text(p);
                    AppExecutors.run(() -> AppLock.checkPin(app, pin), ok -> {
                        if (!isAdded()) return;
                        if (Boolean.TRUE.equals(ok)) then.run();
                        else {
                            Toast.makeText(requireContext(), R.string.pin_wrong, Toast.LENGTH_SHORT).show();
                            refreshSecurity();
                        }
                    });
                })
                .show();
    }
}
