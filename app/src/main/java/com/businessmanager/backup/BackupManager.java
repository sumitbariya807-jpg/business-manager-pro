package com.businessmanager.backup;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;

import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.businessmanager.BuildConfig;
import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.AuditAction;
import com.businessmanager.data.entity.AuditLog;
import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.pdf.PdfFiles;
import com.businessmanager.utils.Attachments;
import com.businessmanager.utils.CsvWriter;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipOutputStream;

/**
 * Backup and restore through files the user picks (Storage Access Framework): Google Drive,
 * a USB drive, Downloads ... Nothing is uploaded anywhere automatically.
 *
 * Backup zip: backup_info.json + database/business_manager.db + files/business_logo.png + files/business_signature.png
 * + files/attachments/*. Restore always saves a safety copy of the current data first.
 */
public final class BackupManager {

    static final String DB_ENTRY = "database/" + AppDatabase.DATABASE_NAME;
    static final String LOGO_ENTRY = "files/business_logo.png";
    static final String SIGNATURE_ENTRY = "files/business_signature.png";
    static final String ATTACH_PREFIX = "files/attachments/";
    private static final int SAFETY_COPIES_KEPT = 3;

    private BackupManager() {
    }

    public static String suggestedFileName(long nowMillis) {
        java.time.LocalDateTime t = java.time.Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDateTime();
        return String.format(java.util.Locale.ENGLISH, "BusinessManager_backup_%04d-%02d-%02d_%02d%02d.zip",
                t.getYear(), t.getMonthValue(), t.getDayOfMonth(), t.getHour(), t.getMinute());
    }

    // ------------------------------------------------------------------ backup

    @WorkerThread
    public static RepoResult<BackupInfo> backupTo(Context ctx, Uri target) {
        try (OutputStream os = ctx.getContentResolver().openOutputStream(target)) {
            if (os == null) return RepoResult.error(RepoResult.Code.ERROR, "Could not open the chosen file");
            BackupInfo info = writeBackup(ctx, os);
            audit(ctx, AuditAction.BACKUP, "Backup created (" + info.invoices + " invoices, "
                    + info.payments + " payments)");
            return RepoResult.ok(info);
        } catch (IOException | RuntimeException e) {
            return RepoResult.error(RepoResult.Code.ERROR, "Backup failed: " + e.getMessage());
        }
    }

    private static BackupInfo writeBackup(Context ctx, OutputStream os) throws IOException {
        AppDatabase.checkpoint(ctx);
        AppDatabase db = AppDatabase.getInstance(ctx);
        SupportSQLiteDatabase sql = db.getOpenHelper().getWritableDatabase();
        BackupInfo info = new BackupInfo();
        info.schemaVersion = AppDatabase.SCHEMA_VERSION;
        info.appVersion = BuildConfig.VERSION_NAME;
        info.createdAtMillis = System.currentTimeMillis();
        BusinessProfile p = db.businessProfileDao().getNow();
        info.businessName = p == null ? "" : p.businessName;
        info.customers = count(sql, "customers");
        info.invoices = count(sql, "invoices");
        info.payments = count(sql, "payments");
        info.expenses = count(sql, "expenses");
        info.purchases = count(sql, "purchases");
        File[] attachments = Attachments.dir(ctx).listFiles();
        info.attachments = attachments == null ? 0 : attachments.length;

        File dbFile = ctx.getDatabasePath(AppDatabase.DATABASE_NAME);
        try (ZipOutputStream zip = new ZipOutputStream(os)) {
            ZipUtils.addText(zip, BackupInfo.FILE_NAME, info.toJson());
            // The database is copied while the single DB thread is busy here, so nothing writes to it meanwhile.
            ZipUtils.addFile(zip, dbFile, DB_ENTRY);
            File logo = PdfFiles.logoFile(ctx);
            if (logo.exists()) ZipUtils.addFile(zip, logo, LOGO_ENTRY);
            File sig = PdfFiles.signatureFile(ctx);
            if (sig.exists()) ZipUtils.addFile(zip, sig, SIGNATURE_ENTRY);
            if (attachments != null) {
                for (File f : attachments) if (f.isFile()) ZipUtils.addFile(zip, f, ATTACH_PREFIX + f.getName());
            }
        }
        return info;
    }

    private static int count(SupportSQLiteDatabase sql, String table) {
        try (Cursor c = sql.query("SELECT COUNT(*) FROM " + table)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    // ------------------------------------------------------------------ restore

    /** Reads a chosen backup file and checks it, without changing anything. */
    @WorkerThread
    public static RepoResult<BackupInfo> inspect(Context ctx, Uri source) {
        File dir = workDir(ctx);
        try {
            unpack(ctx, source, dir);
            return RepoResult.ok(validate(dir));
        } catch (IOException | RuntimeException e) {
            ZipUtils.deleteRecursive(dir);
            return RepoResult.error(RepoResult.Code.VALIDATION, e.getMessage());
        }
    }

    /**
     * Replaces all app data with the backup checked by {@link #inspect}. Saves a safety copy
     * of the current data first. The app must restart afterwards.
     */
    @WorkerThread
    public static RepoResult<File> restoreInspected(Context ctx) {
        File dir = workDir(ctx);
        File safety;
        try {
            validate(dir);
            safety = writeSafetyCopy(ctx);
        } catch (IOException | RuntimeException e) {
            return RepoResult.error(RepoResult.Code.ERROR, "Nothing was changed. " + e.getMessage());
        }
        try {
            AppDatabase.closeInstance();
            File dbFile = ctx.getDatabasePath(AppDatabase.DATABASE_NAME);
            for (String suffix : new String[]{"", "-wal", "-shm", "-journal"}) {
                //noinspection ResultOfMethodCallIgnored
                new File(dbFile.getPath() + suffix).delete();
            }
            ZipUtils.copyFile(new File(dir, DB_ENTRY), dbFile);

            File logo = PdfFiles.logoFile(ctx);
            File newLogo = new File(dir, LOGO_ENTRY);
            //noinspection ResultOfMethodCallIgnored
            logo.delete();
            if (newLogo.exists()) ZipUtils.copyFile(newLogo, logo);

            File sig = PdfFiles.signatureFile(ctx);
            File newSig = new File(dir, SIGNATURE_ENTRY);
            //noinspection ResultOfMethodCallIgnored
            sig.delete();
            if (newSig.exists()) ZipUtils.copyFile(newSig, sig);

            File attachDir = Attachments.dir(ctx);
            ZipUtils.deleteRecursive(attachDir);
            attachDir = Attachments.dir(ctx);
            File[] restored = new File(dir, ATTACH_PREFIX).listFiles();
            if (restored != null) for (File f : restored) ZipUtils.copyFile(f, new File(attachDir, f.getName()));

            ZipUtils.deleteRecursive(dir);
            audit(ctx, AuditAction.RESTORE, "Data restored from backup. Safety copy: " + safety.getName());
            return RepoResult.ok(safety);
        } catch (IOException | RuntimeException e) {
            // Put the previous data back from the safety copy.
            try (InputStream in = new FileInputStream(safety)) {
                ZipUtils.deleteRecursive(dir);
                ZipUtils.extract(in, dir);
                AppDatabase.closeInstance();
                ZipUtils.copyFile(new File(dir, DB_ENTRY), ctx.getDatabasePath(AppDatabase.DATABASE_NAME));
            } catch (IOException | RuntimeException ignored) {
                // the safety copy file is still kept for a manual restore
            }
            return RepoResult.error(RepoResult.Code.ERROR, "Restore failed: " + e.getMessage()
                    + ". Your previous data was put back. A safety copy is kept in the app.");
        }
    }

    public static void discardInspected(Context ctx) {
        ZipUtils.deleteRecursive(workDir(ctx));
    }

    private static File workDir(Context ctx) {
        return new File(ctx.getCacheDir(), "restore");
    }

    private static void unpack(Context ctx, Uri source, File dir) throws IOException {
        ZipUtils.deleteRecursive(dir);
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        try (InputStream in = ctx.getContentResolver().openInputStream(source)) {
            if (in == null) throw new IOException("Could not open the chosen file");
            ZipUtils.extract(in, dir);
        } catch (java.util.zip.ZipException e) {
            throw new IOException("This is not a Business Manager Pro backup (.zip) file");
        }
    }

    private static BackupInfo validate(File dir) throws IOException {
        File infoFile = new File(dir, BackupInfo.FILE_NAME);
        if (!infoFile.exists()) throw new IOException("This is not a Business Manager Pro backup file");
        BackupInfo info = BackupInfo.parse(new String(readAll(infoFile), StandardCharsets.UTF_8));
        if (info == null) throw new IOException("The backup description is damaged");
        if (info.schemaVersion > AppDatabase.SCHEMA_VERSION) {
            throw new IOException("This backup was made by a newer version of the app (" + info.appVersion
                    + "). Update the app first, then restore.");
        }
        File db = new File(dir, DB_ENTRY);
        if (!db.exists() || !ZipUtils.isSqliteFile(db)) throw new IOException("The database inside the backup is missing or damaged");
        return info;
    }

    private static byte[] readAll(File f) throws IOException {
        try (InputStream in = new FileInputStream(f); java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            ZipUtils.copy(in, out);
            return out.toByteArray();
        }
    }

    // ------------------------------------------------------------------ safety copies

    public static File safetyDir(Context ctx) {
        File d = new File(ctx.getFilesDir(), "safety_backups");
        if (!d.exists()) //noinspection ResultOfMethodCallIgnored
            d.mkdirs();
        return d;
    }

    /** Most recent first. */
    public static List<File> safetyCopies(Context ctx) {
        File[] files = safetyDir(ctx).listFiles((d, n) -> n.endsWith(".zip"));
        List<File> list = new ArrayList<>(files == null ? new ArrayList<>() : Arrays.asList(files));
        list.sort((a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        return list;
    }

    private static File writeSafetyCopy(Context ctx) throws IOException {
        File f = new File(safetyDir(ctx), "before_restore_" + System.currentTimeMillis() + ".zip");
        try (OutputStream os = new FileOutputStream(f)) {
            writeBackup(ctx, os);
        }
        List<File> all = safetyCopies(ctx);
        for (int i = SAFETY_COPIES_KEPT; i < all.size(); i++) //noinspection ResultOfMethodCallIgnored
            all.get(i).delete();
        return f;
    }

    // ------------------------------------------------------------------ CSV export

    /** All business tables as CSV files in one zip, readable in Excel / Google Sheets. */
    @WorkerThread
    public static RepoResult<Integer> exportCsvTo(Context ctx, Uri target) {
        try (OutputStream os = ctx.getContentResolver().openOutputStream(target)) {
            if (os == null) return RepoResult.error(RepoResult.Code.ERROR, "Could not open the chosen file");
            SupportSQLiteDatabase sql = AppDatabase.getInstance(ctx).getOpenHelper().getWritableDatabase();
            ZoneId zone = ZoneId.systemDefault();
            int rows = 0;
            try (ZipOutputStream zip = new ZipOutputStream(os)) {
                ZipUtils.addText(zip, "README.txt", CsvExport.readme());
                for (String table : CsvExport.TABLES) {
                    CsvWriter w = new CsvWriter();
                    try (Cursor c = sql.query("SELECT * FROM " + table + " ORDER BY id")) {
                        int n = c.getColumnCount();
                        String[] cols = new String[n];
                        String[] head = new String[n];
                        for (int i = 0; i < n; i++) {
                            cols[i] = c.getColumnName(i);
                            head[i] = CsvExport.header(cols[i]);
                        }
                        w.row((Object[]) head);
                        while (c.moveToNext()) {
                            Object[] cells = new Object[n];
                            for (int i = 0; i < n; i++) {
                                cells[i] = c.isNull(i) ? "" : CsvExport.cell(cols[i], c.getString(i), zone);
                            }
                            w.row(cells);
                            rows++;
                        }
                    }
                    ZipUtils.addText(zip, table + ".csv", w.toString());
                }
            }
            return RepoResult.ok(rows);
        } catch (IOException | RuntimeException e) {
            return RepoResult.error(RepoResult.Code.ERROR, "Export failed: " + e.getMessage());
        }
    }

    private static void audit(Context ctx, AuditAction action, String summary) {
        AuditLog log = new AuditLog();
        log.entityType = "backup";
        log.entityId = 0;
        log.action = action;
        log.summary = summary;
        log.createdAt = System.currentTimeMillis();
        AppDatabase.getInstance(ctx).auditLogDao().insert(log);
    }

    @Nullable
    public static File latestSafetyCopy(Context ctx) {
        List<File> l = safetyCopies(ctx);
        return l.isEmpty() ? null : l.get(0);
    }
}
