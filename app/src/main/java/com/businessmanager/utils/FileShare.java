package com.businessmanager.utils;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import androidx.annotation.WorkerThread;
import androidx.core.content.FileProvider;

import com.businessmanager.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;

/** Writes export files to cache/exports and opens the Android share sheet for them. */
public final class FileShare {

    private FileShare() {
    }

    public static File exportsDir(Context ctx) {
        File d = new File(ctx.getCacheDir(), "exports");
        if (!d.exists()) //noinspection ResultOfMethodCallIgnored
            d.mkdirs();
        return d;
    }

    @WorkerThread
    public static File writeText(Context ctx, String fileName, String text) throws IOException {
        File f = new File(exportsDir(ctx), fileName);
        try (Writer w = new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8)) {
            w.write(text);
        }
        return f;
    }

    public static void share(Context ctx, File file, String mime, String subject) {
        Uri uri = FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".fileprovider", file);
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType(mime);
        send.putExtra(Intent.EXTRA_STREAM, uri);
        send.putExtra(Intent.EXTRA_SUBJECT, subject);
        send.setClipData(ClipData.newRawUri(subject, uri));
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        Intent chooser = Intent.createChooser(send, subject);
        chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            ctx.startActivity(chooser);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(ctx, R.string.no_app_for_action, Toast.LENGTH_SHORT).show();
        }
    }
}
