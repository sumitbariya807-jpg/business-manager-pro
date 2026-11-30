package com.businessmanager.backup;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** Zip helpers. Extraction refuses entries that would escape the target folder ("zip slip"). */
public final class ZipUtils {

    /** A restore never needs more than this (protects against zip bombs). */
    public static final long MAX_TOTAL_BYTES = 2L * 1024 * 1024 * 1024;

    private ZipUtils() {
    }

    public static void addFile(ZipOutputStream zip, File f, String entryName) throws IOException {
        zip.putNextEntry(new ZipEntry(entryName));
        try (InputStream in = new FileInputStream(f)) {
            copy(in, zip);
        }
        zip.closeEntry();
    }

    public static void addText(ZipOutputStream zip, String entryName, String text) throws IOException {
        zip.putNextEntry(new ZipEntry(entryName));
        zip.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    /** Extracts every entry into {@code dir}. */
    public static void extract(InputStream source, File dir) throws IOException {
        String root = dir.getCanonicalPath() + File.separator;
        long total = 0;
        try (ZipInputStream zip = new ZipInputStream(source)) {
            ZipEntry e;
            byte[] buf = new byte[64 * 1024];
            while ((e = zip.getNextEntry()) != null) {
                File out = new File(dir, e.getName());
                if (!out.getCanonicalPath().startsWith(root)) {
                    throw new IOException("Unsafe entry in backup: " + e.getName());
                }
                if (e.isDirectory()) {
                    //noinspection ResultOfMethodCallIgnored
                    out.mkdirs();
                    continue;
                }
                File parent = out.getParentFile();
                if (parent != null && !parent.exists()) //noinspection ResultOfMethodCallIgnored
                    parent.mkdirs();
                try (OutputStream os = new FileOutputStream(out)) {
                    int n;
                    while ((n = zip.read(buf)) > 0) {
                        total += n;
                        if (total > MAX_TOTAL_BYTES) throw new IOException("Backup is too large");
                        os.write(buf, 0, n);
                    }
                }
            }
        }
    }

    public static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[64 * 1024];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
    }

    public static void copyFile(File from, File to) throws IOException {
        try (InputStream in = new FileInputStream(from); OutputStream out = new FileOutputStream(to)) {
            copy(in, out);
        }
    }

    public static void deleteRecursive(File f) {
        if (f == null || !f.exists()) return;
        File[] children = f.listFiles();
        if (children != null) for (File c : children) deleteRecursive(c);
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }

    /** SQLite files start with the 16-byte header "SQLite format 3\0". */
    public static boolean isSqliteFile(File f) {
        byte[] head = new byte[16];
        try (InputStream in = new FileInputStream(f)) {
            if (in.read(head) != 16) return false;
        } catch (IOException e) {
            return false;
        }
        return new String(head, 0, 15, java.nio.charset.StandardCharsets.US_ASCII).equals("SQLite format 3") && head[15] == 0;
    }
}
