package com.businessmanager.ui.common;

import android.net.Uri;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.businessmanager.R;
import com.businessmanager.pdf.PdfActions;
import com.businessmanager.pdf.PdfFiles;

import java.io.File;
import java.io.IOException;

/**
 * What to do with a freshly generated PDF: preview, WhatsApp, Gmail, share, print, save or open.
 * Create it in the fragment's onCreate() (it registers the "Save as" file picker).
 */
public final class PdfFlow {

    public enum Purpose { PREVIEW, WHATSAPP, GMAIL, SHARE, PRINT, SAVE, OPEN }

    private final Fragment fragment;
    private final ActivityResultLauncher<String> saveLauncher;
    private File pendingSave;

    public PdfFlow(Fragment fragment) {
        this.fragment = fragment;
        saveLauncher = fragment.registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/pdf"), this::onSaveLocation);
    }

    public void handle(Purpose purpose, File file, String subject, String message, @Nullable String email) {
        switch (purpose) {
            case PREVIEW:
                NavHostFragment.findNavController(fragment).navigate(R.id.pdfPreviewFragment,
                        PdfPreviewFragment.args(file, subject, message, email));
                break;
            case WHATSAPP:
                PdfActions.shareWhatsApp(fragment.requireContext(), file, subject, message);
                break;
            case GMAIL:
                PdfActions.shareGmail(fragment.requireContext(), file, subject, message, email);
                break;
            case PRINT:
                PdfActions.print(fragment.requireContext(), file, subject);
                break;
            case SAVE:
                pendingSave = file;
                saveLauncher.launch(file.getName());
                break;
            case OPEN:
                PdfActions.openExternal(fragment.requireContext(), file);
                break;
            case SHARE:
            default:
                PdfActions.share(fragment.requireContext(), file, subject, message);
                break;
        }
    }

    private void onSaveLocation(@Nullable Uri uri) {
        File f = pendingSave;
        pendingSave = null;
        if (uri == null || f == null) return;
        try {
            PdfFiles.copyTo(fragment.requireContext(), f, uri);
            Toast.makeText(fragment.requireContext(), R.string.pdf_saved, Toast.LENGTH_SHORT).show();
        } catch (IOException e) {
            Toast.makeText(fragment.requireContext(), e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    /** Opens WhatsApp with a ready message for this phone number (the user presses send). */
    public static void whatsAppText(Fragment f, String phone, String message) {
        String link = com.businessmanager.utils.PhoneUtils.whatsAppLink(phone, message);
        android.content.Intent i;
        if (link != null) {
            i = new android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(link));
        } else {
            // No usable phone number: let the user pick an app and a contact.
            android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(android.content.Intent.EXTRA_TEXT, message);
            i = android.content.Intent.createChooser(send, f.getString(R.string.action_share));
        }
        try {
            f.startActivity(i);
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(f.requireContext(), R.string.no_app_for_action, Toast.LENGTH_SHORT).show();
        }
    }

}
