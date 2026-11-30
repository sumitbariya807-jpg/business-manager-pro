package com.businessmanager.ui.settings;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.businessmanager.R;
import com.businessmanager.backup.BackupInfo;
import com.businessmanager.backup.BackupManager;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.utils.AppExecutors;
import com.businessmanager.utils.Formatters;
import com.businessmanager.utils.ThemeHelper;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.io.File;
import java.util.List;

/**
 * Backup / restore through the system file picker (SAF), CSV export, and the automatic
 * safety copy that is made before every restore.
 */
public class BackupFragment extends Fragment {

    private static final String KEY_LAST_BACKUP = "last_backup_millis";

    private ActivityResultLauncher<String> createBackup, createCsv;
    private ActivityResultLauncher<String[]> openBackup;
    private Application app;
    private LinearProgressIndicator progress;
    private TextView tvLast, tvSafety;
    private View[] buttons;
    private boolean busy;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        createBackup = registerForActivityResult(new ActivityResultContracts.CreateDocument("application/zip"), this::onBackupTarget);
        createCsv = registerForActivityResult(new ActivityResultContracts.CreateDocument("application/zip"), this::onCsvTarget);
        openBackup = registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::onRestoreSource);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_backup, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(v, savedInstanceState);
        app = requireActivity().getApplication();
        progress = v.findViewById(R.id.progress);
        tvLast = v.findViewById(R.id.tv_last_backup);
        tvSafety = v.findViewById(R.id.tv_safety);
        View backup = v.findViewById(R.id.btn_backup);
        View restore = v.findViewById(R.id.btn_restore);
        View csv = v.findViewById(R.id.btn_export_csv_all);
        View safety = v.findViewById(R.id.btn_restore_safety);
        buttons = new View[]{backup, restore, csv, safety};
        backup.setOnClickListener(x -> createBackup.launch(BackupManager.suggestedFileName(System.currentTimeMillis())));
        restore.setOnClickListener(x -> openBackup.launch(new String[]{"application/zip", "application/x-zip-compressed",
                "application/octet-stream"}));
        csv.setOnClickListener(x -> createCsv.launch("BusinessManager_data_csv.zip"));
        safety.setOnClickListener(x -> {
            File f = BackupManager.latestSafetyCopy(app);
            if (f != null) onRestoreSource(Uri.fromFile(f));
        });
        refreshInfo();
    }

    private SharedPreferences prefs() {
        return app.getSharedPreferences(ThemeHelper.PREFS, Context.MODE_PRIVATE);
    }

    private void refreshInfo() {
        long last = prefs().getLong(KEY_LAST_BACKUP, 0);
        tvLast.setText(last == 0 ? getString(R.string.backup_never) : getString(R.string.backup_last, Formatters.dateTime(last)));
        List<File> copies = BackupManager.safetyCopies(app);
        if (copies.isEmpty()) {
            tvSafety.setText(R.string.safety_body);
            buttons[3].setEnabled(false);
        } else {
            tvSafety.setText(getString(R.string.safety_count, copies.size(), Formatters.dateTime(copies.get(0).lastModified())));
            buttons[3].setEnabled(!busy);
        }
    }

    private void setBusy(boolean b) {
        busy = b;
        progress.setVisibility(b ? View.VISIBLE : View.GONE);
        for (View btn : buttons) btn.setEnabled(!b);
        if (!b) refreshInfo();
    }

    private void onBackupTarget(@Nullable Uri uri) {
        if (uri == null) return;
        setBusy(true);
        AppExecutors.run(() -> BackupManager.backupTo(app, uri), res -> {
            if (!isAdded()) return;
            if (res.isOk()) prefs().edit().putLong(KEY_LAST_BACKUP, System.currentTimeMillis()).apply();
            setBusy(false);
            if (res.isOk()) {
                BackupInfo i = res.data;
                Toast.makeText(requireContext(), getString(R.string.backup_done, i.invoices, i.payments, i.attachments),
                        Toast.LENGTH_LONG).show();
            } else {
                error(res.message);
            }
        });
    }

    private void onCsvTarget(@Nullable Uri uri) {
        if (uri == null) return;
        setBusy(true);
        AppExecutors.run(() -> BackupManager.exportCsvTo(app, uri), res -> {
            if (!isAdded()) return;
            setBusy(false);
            if (res.isOk()) Toast.makeText(requireContext(), getString(R.string.export_csv_done, res.data), Toast.LENGTH_LONG).show();
            else error(res.message);
        });
    }

    private void onRestoreSource(@Nullable Uri uri) {
        if (uri == null) return;
        setBusy(true);
        AppExecutors.run(() -> BackupManager.inspect(app, uri), res -> {
            if (!isAdded()) return;
            setBusy(false);
            if (!res.isOk()) {
                error(res.message);
                return;
            }
            BackupInfo i = res.data;
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.restore_confirm_title)
                    .setMessage(getString(R.string.restore_confirm_body, Formatters.dateTime(i.createdAtMillis),
                            i.businessName.isEmpty() ? "-" : i.businessName, i.appVersion, i.customers, i.invoices,
                            i.payments, i.expenses, i.purchases))
                    .setNegativeButton(android.R.string.cancel, (d, w) -> BackupManager.discardInspected(app))
                    .setPositiveButton(R.string.restore_replace, (d, w) -> restore())
                    .setCancelable(false)
                    .show();
        });
    }

    private void restore() {
        setBusy(true);
        AppExecutors.run(() -> BackupManager.restoreInspected(app), (RepoResult<File> res) -> {
            if (!isAdded()) return;
            if (!res.isOk()) {
                setBusy(false);
                error(res.message);
                return;
            }
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.restore_done_title)
                    .setMessage(R.string.restore_done_body)
                    .setCancelable(false)
                    .setPositiveButton(R.string.restart_now, (d, w) -> restartApp())
                    .show();
        });
    }

    /** Starts the app fresh so every screen and the database reload from the restored files. */
    private void restartApp() {
        Context ctx = requireContext().getApplicationContext();
        Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
        if (launch != null) {
            ctx.startActivity(Intent.makeRestartActivityTask(launch.getComponent()));
        }
        Runtime.getRuntime().exit(0);
    }

    private void error(String message) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage(message == null ? getString(R.string.error_generic) : message)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }
}
