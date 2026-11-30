package com.businessmanager.pdf;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.businessmanager.R;

import java.io.File;

/**
 * Share, email, print and open PDFs. Every action opens another app and lets the user
 * decide — nothing is sent automatically.
 */
public final class PdfActions {

    public static final String WHATSAPP = "com.whatsapp";
    public static final String WHATSAPP_BUSINESS = "com.whatsapp.w4b";
    public static final String GMAIL = "com.google.android.gm";

    private PdfActions() {
    }

    private static Intent sendIntent(Context ctx, File pdf, String subject, String message) {
        Uri uri = PdfFiles.shareUri(ctx, pdf);
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("application/pdf");
        i.putExtra(Intent.EXTRA_STREAM, uri);
        i.putExtra(Intent.EXTRA_SUBJECT, subject);
        i.putExtra(Intent.EXTRA_TEXT, message);
        i.setClipData(ClipData.newRawUri(subject, uri));
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return i;
    }

    /** Android share sheet: the user picks any app. */
    public static void share(Context ctx, File pdf, String subject, String message) {
        Intent chooser = Intent.createChooser(sendIntent(ctx, pdf, subject, message), subject);
        chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        start(ctx, chooser);
    }

    /** WhatsApp (or WhatsApp Business). The user chooses the chat and presses send. */
    public static void shareWhatsApp(Context ctx, File pdf, String subject, String message) {
        for (String pkg : new String[]{WHATSAPP, WHATSAPP_BUSINESS}) {
            Intent i = sendIntent(ctx, pdf, subject, message);
            i.setPackage(pkg);
            try {
                ctx.startActivity(i);
                return;
            } catch (ActivityNotFoundException ignored) {
                // try the next one
            }
        }
        Toast.makeText(ctx, R.string.whatsapp_not_installed, Toast.LENGTH_SHORT).show();
        share(ctx, pdf, subject, message);
    }

    /** Gmail with the PDF attached and the customer's email filled in (if known). */
    public static void shareGmail(Context ctx, File pdf, String subject, String message, @Nullable String toEmail) {
        Intent i = sendIntent(ctx, pdf, subject, message);
        if (toEmail != null && !toEmail.isEmpty()) i.putExtra(Intent.EXTRA_EMAIL, new String[]{toEmail});
        i.setPackage(GMAIL);
        try {
            ctx.startActivity(i);
        } catch (ActivityNotFoundException e) {
            i.setPackage(null);
            start(ctx, Intent.createChooser(i, subject));
        }
    }

    /** Opens the PDF in an installed PDF viewer. */
    public static void openExternal(Context ctx, File pdf) {
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(PdfFiles.shareUri(ctx, pdf), "application/pdf");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        start(ctx, i);
    }

    /** System print dialog (also offers "Save as PDF"). */
    public static void print(Context ctx, File pdf, String jobName) {
        PrintManager pm = (PrintManager) ctx.getSystemService(Context.PRINT_SERVICE);
        if (pm == null) {
            Toast.makeText(ctx, R.string.no_app_for_action, Toast.LENGTH_SHORT).show();
            return;
        }
        PrintAttributes attrs = new PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .build();
        pm.print(jobName, new PdfPrintAdapter(pdf, jobName), attrs);
    }

    private static void start(Context ctx, Intent i) {
        try {
            ctx.startActivity(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(ctx, R.string.no_app_for_action, Toast.LENGTH_SHORT).show();
        }
    }
}
