package com.businessmanager.security;

import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;

import com.businessmanager.R;
import com.businessmanager.utils.AppExecutors;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/** Full-screen PIN / fingerprint prompt shown on top of the app while it is locked. */
public class LockActivity extends AppCompatActivity {

    private TextInputLayout tilPin;
    private TextInputEditText etPin;
    private MaterialButton btnUnlock;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lock);
        tilPin = findViewById(R.id.til_pin);
        etPin = findViewById(R.id.et_pin);
        btnUnlock = findViewById(R.id.btn_unlock);
        MaterialButton btnBio = findViewById(R.id.btn_biometric);
        btnUnlock.setOnClickListener(v -> tryPin());
        etPin.setOnEditorActionListener((TextView v, int actionId, KeyEvent e) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                tryPin();
                return true;
            }
            return false;
        });
        findViewById(R.id.btn_forgot_pin).setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.forgot_pin_title)
                .setMessage(R.string.forgot_pin_body)
                .setPositiveButton(android.R.string.ok, null)
                .show());
        boolean bio = AppLock.isBiometricEnabled(this) && AppLock.canUseBiometric(this);
        btnBio.setVisibility(bio ? View.VISIBLE : View.GONE);
        btnBio.setOnClickListener(v -> showBiometric());
        // Back leaves the app instead of skipping the lock.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                moveTaskToBack(true);
            }
        });
        if (bio && savedInstanceState == null) showBiometric();
    }

    private void tryPin() {
        String pin = etPin.getText() == null ? "" : etPin.getText().toString();
        long wait = AppLock.lockoutRemainingMs(this);
        if (wait > 0) {
            tilPin.setError(getString(R.string.pin_locked_out, (int) Math.ceil(wait / 1000.0)));
            return;
        }
        btnUnlock.setEnabled(false);
        AppExecutors.run(() -> AppLock.checkPin(getApplicationContext(), pin), ok -> {
            btnUnlock.setEnabled(true);
            if (Boolean.TRUE.equals(ok)) {
                finish();
            } else {
                etPin.setText("");
                long w = AppLock.lockoutRemainingMs(this);
                tilPin.setError(w > 0 ? getString(R.string.pin_locked_out, (int) Math.ceil(w / 1000.0))
                        : getString(R.string.pin_wrong));
            }
        });
    }

    private void showBiometric() {
        BiometricPrompt prompt = new BiometricPrompt(this, ContextCompat.getMainExecutor(this),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                        AppLock.markUnlocked();
                        finish();
                    }
                });
        prompt.authenticate(new BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.unlock_title))
                .setSubtitle(getString(R.string.app_name))
                .setNegativeButtonText(getString(R.string.use_pin))
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                .build());
    }
}
