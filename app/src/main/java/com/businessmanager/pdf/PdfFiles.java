package com.businessmanager.pdf;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Where PDFs, the business logo and the signature are stored, and how other apps get access to them. */
public final class PdfFiles {

    private PdfFiles() {
    }

    /** Generated PDFs live in the app's private cache; they are shared through FileProvider. */
    public static File pdfFile(Context ctx, String documentNumber) {
        String safe = documentNumber.replaceAll("[^A-Za-z0-9_-]", "_");
        return new File(new File(ctx.getCacheDir(), "pdfs"), safe + ".pdf");
    }

    public static Uri shareUri(Context ctx, File file) {
        return FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".fileprovider", file);
    }

    public static File logoFile(Context ctx) {
        return new File(ctx.getFilesDir(), "business_logo.png");
    }

    @Nullable
    public static Bitmap loadLogo(Context ctx) {
        File f = logoFile(ctx);
        return f.exists() ? BitmapFactory.decodeFile(f.getAbsolutePath()) : null;
    }

    /** The authorised signatory's signature (transparent PNG), printed above "Authorised Signatory". */
    public static File signatureFile(Context ctx) {
        return new File(ctx.getFilesDir(), "business_signature.png");
    }

    @Nullable
    public static Bitmap loadSignature(Context ctx) {
        File f = signatureFile(ctx);
        return f.exists() ? BitmapFactory.decodeFile(f.getAbsolutePath()) : null;
    }

    /** Copies a PDF to a location the user picked (Save PDF). */
    public static void copyTo(Context ctx, File source, Uri target) throws IOException {
        try (InputStream in = new FileInputStream(source);
             OutputStream out = ctx.getContentResolver().openOutputStream(target)) {
            if (out == null) throw new IOException("Cannot open destination");
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }
}
