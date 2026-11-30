package com.businessmanager.backup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.time.ZoneId;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class BackupFormatTest {

    @Test
    public void backupInfoRoundTrip() {
        BackupInfo b = new BackupInfo();
        b.schemaVersion = 2;
        b.appVersion = "1.0.0";
        b.createdAtMillis = 1_795_000_000_000L;
        b.businessName = "Shree \"Event\" Setup\\Mandap";
        b.invoices = 12;
        b.attachments = 3;
        BackupInfo r = BackupInfo.parse(b.toJson());
        assertEquals(2, r.schemaVersion);
        assertEquals("1.0.0", r.appVersion);
        assertEquals(1_795_000_000_000L, r.createdAtMillis);
        assertEquals("Shree \"Event\" Setup\\Mandap", r.businessName);
        assertEquals(12, r.invoices);
        assertEquals(3, r.attachments);
    }

    @Test
    public void rejectsOtherJson() {
        assertNull(BackupInfo.parse("{\"format\": \"something-else\", \"schemaVersion\": 2}"));
        assertNull(BackupInfo.parse(null));
        assertNull(BackupInfo.parse("{\"format\": \"business-manager-pro-backup\"}")); // no schema version
    }

    @Test
    public void extractsNormalEntriesAndRefusesZipSlip() throws IOException {
        File dir = Files.createTempDirectory("bm").toFile();
        ZipUtils.extract(new ByteArrayInputStream(zip("files/attachments/a.jpg", "x")), dir);
        assertTrue(new File(dir, "files/attachments/a.jpg").exists());
        try {
            ZipUtils.extract(new ByteArrayInputStream(zip("../evil.txt", "x")), dir);
            fail("zip slip must be refused");
        } catch (IOException expected) {
            assertFalse(new File(dir.getParentFile(), "evil.txt").exists());
        }
        ZipUtils.deleteRecursive(dir);
        assertFalse(dir.exists());
    }

    @Test
    public void detectsSqliteFiles() throws IOException {
        File good = File.createTempFile("bmdb", ".db");
        try (FileOutputStream o = new FileOutputStream(good)) {
            o.write("SQLite format 3\0and more".getBytes("US-ASCII"));
        }
        File bad = File.createTempFile("bmdb", ".db");
        try (FileOutputStream o = new FileOutputStream(bad)) {
            o.write("not a database at all".getBytes("US-ASCII"));
        }
        assertTrue(ZipUtils.isSqliteFile(good));
        assertFalse(ZipUtils.isSqliteFile(bad));
        good.delete();
        bad.delete();
    }

    @Test
    public void csvColumnsAreReadable() {
        ZoneId utc = ZoneId.of("UTC");
        assertEquals("amount_rs", CsvExport.header("amount_paise"));
        assertEquals("quantity", CsvExport.header("quantity_milli"));
        assertEquals("tax_rate_percent", CsvExport.header("tax_rate_bp"));
        assertEquals("36150.00", CsvExport.cell("total_paise", "3615000", utc));
        assertEquals("2.5", CsvExport.cell("quantity_milli", "2500", utc));
        assertEquals("18", CsvExport.cell("tax_rate_bp", "1800", utc));
        assertEquals("2026-11-17", CsvExport.cell("invoice_date", String.valueOf(java.time.LocalDate.of(2026, 11, 17).toEpochDay()), utc));
        assertEquals("1", CsvExport.cell("remind_on_due_date", "1", utc)); // a flag, not a date
        assertEquals("1970-01-01 00:00", CsvExport.cell("created_at", "1", utc));
        assertEquals("abc", CsvExport.cell("total_paise", "abc", utc));
    }

    private static byte[] zip(String name, String content) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(out)) {
            z.putNextEntry(new ZipEntry(name));
            z.write(content.getBytes("UTF-8"));
            z.closeEntry();
        }
        return out.toByteArray();
    }
}
