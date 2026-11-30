package com.businessmanager.viewmodel;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.data.repository.SettingsRepository;
import com.businessmanager.pdf.PdfFiles;
import com.businessmanager.ui.common.SingleEvent;
import com.businessmanager.utils.AppExecutors;
import com.businessmanager.utils.SignatureCleaner;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Business profile form. A newly picked logo is kept in memory and only written to
 * the app's private storage when the user presses Save.
 */
public class BusinessProfileViewModel extends AndroidViewModel {

    private static final int LOGO_MAX_PX = 600;

    private final SettingsRepository repository;
    private final MutableLiveData<BusinessProfile> loaded = new MutableLiveData<>();
    private final MutableLiveData<Bitmap> logo = new MutableLiveData<>();
    private final MutableLiveData<Bitmap> signature = new MutableLiveData<>();
    private final MutableLiveData<SingleEvent<RepoResult<Boolean>>> saveResult = new MutableLiveData<>();
    private final MutableLiveData<SingleEvent<String>> message = new MutableLiveData<>();
    private boolean started, formFilled, logoChanged, signatureChanged;
    private static final int SIGNATURE_MAX_PX = 1400;

    public BusinessProfileViewModel(@NonNull Application app) {
        super(app);
        repository = new SettingsRepository(app);
    }

    public void start() {
        if (started) return;
        started = true;
        AppExecutors.run(repository::getProfileSync, loaded::setValue);
        AppExecutors.run(() -> PdfFiles.loadLogo(getApplication()), logo::setValue);
        AppExecutors.run(() -> PdfFiles.loadSignature(getApplication()), signature::setValue);
    }

    public LiveData<Bitmap> getSignature() {
        return signature;
    }

    /**
     * A photo of the signature on white paper: the paper is made transparent and the
     * picture is cropped to the ink, so it sits cleanly above "Authorised Signatory".
     */
    public void pickSignature(Uri uri) {
        AppExecutors.run(() -> {
            Bitmap photo = decode(uri, SIGNATURE_MAX_PX);
            if (photo == null) return null;
            int w = photo.getWidth(), h = photo.getHeight();
            int[] px = new int[w * h];
            photo.getPixels(px, 0, w, 0, 0, w, h);
            SignatureCleaner.Result r = SignatureCleaner.clean(px, w, h);
            if (r == null) return null;
            return Bitmap.createBitmap(r.pixels, r.width, r.height, Bitmap.Config.ARGB_8888);
        }, bmp -> {
            if (bmp == null) {
                message.setValue(new SingleEvent<>("signature_failed"));
            } else {
                signature.setValue(bmp);
                signatureChanged = true;
            }
        });
    }

    public void removeSignature() {
        signature.setValue(null);
        signatureChanged = true;
    }

    public boolean hasUnsavedImages() {
        return logoChanged || signatureChanged;
    }

    public LiveData<BusinessProfile> getLoaded() {
        return loaded;
    }

    public LiveData<Bitmap> getLogo() {
        return logo;
    }

    public LiveData<SingleEvent<RepoResult<Boolean>>> getSaveResult() {
        return saveResult;
    }

    public LiveData<SingleEvent<String>> getMessage() {
        return message;
    }

    public boolean isFormFilled() {
        return formFilled;
    }

    public void markFormFilled() {
        formFilled = true;
    }

    /** Decodes the picked image, scaled down so the PDF stays small. */
    public void pickLogo(Uri uri) {
        AppExecutors.run(() -> decode(uri, LOGO_MAX_PX), bmp -> {
            if (bmp == null) {
                message.setValue(new SingleEvent<>("logo_failed"));
            } else {
                logo.setValue(bmp);
                logoChanged = true;
            }
        });
    }

    public void removeLogo() {
        logo.setValue(null);
        logoChanged = true;
    }

    public void save(BusinessProfile p) {
        Bitmap bmp = logo.getValue();
        boolean writeLogo = logoChanged;
        Bitmap sig = signature.getValue();
        boolean writeSignature = signatureChanged;
        AppExecutors.run(() -> {
            RepoResult<Boolean> r = repository.saveProfileSync(p);
            if (r.isOk() && writeLogo) {
                File f = PdfFiles.logoFile(getApplication());
                if (bmp == null) {
                    if (f.exists() && !f.delete()) return RepoResult.<Boolean>error(RepoResult.Code.ERROR, "Could not remove the logo");
                } else {
                    try (FileOutputStream out = new FileOutputStream(f)) {
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
                    } catch (IOException e) {
                        return RepoResult.<Boolean>error(RepoResult.Code.ERROR, "Profile saved, but the logo could not be stored");
                    }
                }
            }
            if (r.isOk() && writeSignature) {
                File f = PdfFiles.signatureFile(getApplication());
                if (sig == null) {
                    if (f.exists() && !f.delete()) return RepoResult.<Boolean>error(RepoResult.Code.ERROR, "Could not remove the signature");
                } else {
                    try (FileOutputStream out = new FileOutputStream(f)) {
                        sig.compress(Bitmap.CompressFormat.PNG, 100, out);
                    } catch (IOException e) {
                        return RepoResult.<Boolean>error(RepoResult.Code.ERROR, "Profile saved, but the signature could not be stored");
                    }
                }
            }
            return r;
        }, r -> {
            if (r.isOk()) {
                logoChanged = false;
                signatureChanged = false;
            }
            saveResult.setValue(new SingleEvent<>(r));
        });
    }

    @Nullable
    private Bitmap decode(Uri uri, int maxPx) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = getApplication().getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, bounds);
            }
            if (bounds.outWidth <= 0) return null;
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= maxPx || bounds.outHeight / (sample * 2) >= maxPx) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            try (InputStream in = getApplication().getContentResolver().openInputStream(uri)) {
                return BitmapFactory.decodeStream(in, null, opts);
            }
        } catch (IOException | SecurityException e) {
            return null;
        }
    }
}
