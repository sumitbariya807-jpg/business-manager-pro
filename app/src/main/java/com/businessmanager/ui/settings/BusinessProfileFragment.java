package com.businessmanager.ui.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.businessmanager.R;
import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.viewmodel.BusinessProfileViewModel;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/** Business name, address, logo, GSTIN and default terms printed on every PDF. */
public class BusinessProfileFragment extends Fragment {

    private BusinessProfileViewModel vm;
    private ImageView ivLogo;
    private View btnRemoveLogo;
    private TextInputLayout tilName, tilEmail, tilGstin;
    private TextInputEditText etName, etAddress, etPhone, etEmail, etGstin, etQuoteTerms, etInvoiceTerms, etBank;
    private ActivityResultLauncher<PickVisualMediaRequest> pickLogo, pickSignature;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Android Photo Picker: no storage permission needed.
        pickLogo = registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
            if (uri != null) vm.pickLogo(uri);
        });
        pickSignature = registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
            if (uri != null) vm.pickSignature(uri);
        });
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_business_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        vm = new ViewModelProvider(this).get(BusinessProfileViewModel.class);
        vm.start();

        ivLogo = view.findViewById(R.id.iv_logo);
        btnRemoveLogo = view.findViewById(R.id.btn_remove_logo);
        tilName = view.findViewById(R.id.til_business_name);
        tilEmail = view.findViewById(R.id.til_business_email);
        tilGstin = view.findViewById(R.id.til_gstin);
        etName = view.findViewById(R.id.et_business_name);
        etAddress = view.findViewById(R.id.et_business_address);
        etPhone = view.findViewById(R.id.et_business_phone);
        etEmail = view.findViewById(R.id.et_business_email);
        etGstin = view.findViewById(R.id.et_gstin);
        etQuoteTerms = view.findViewById(R.id.et_quotation_terms);
        etInvoiceTerms = view.findViewById(R.id.et_invoice_terms);
        etBank = view.findViewById(R.id.et_bank_details);

        view.findViewById(R.id.btn_choose_logo).setOnClickListener(v -> pickLogo.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));
        btnRemoveLogo.setOnClickListener(v -> vm.removeLogo());

        ImageView ivSignature = view.findViewById(R.id.iv_signature);
        View tvNoSignature = view.findViewById(R.id.tv_signature_empty);
        View btnRemoveSignature = view.findViewById(R.id.btn_remove_signature);
        view.findViewById(R.id.btn_choose_signature).setOnClickListener(v -> pickSignature.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));
        btnRemoveSignature.setOnClickListener(v -> vm.removeSignature());
        vm.getSignature().observe(getViewLifecycleOwner(), bmp -> {
            ivSignature.setImageBitmap(bmp);
            tvNoSignature.setVisibility(bmp == null ? View.VISIBLE : View.GONE);
            btnRemoveSignature.setVisibility(bmp != null ? View.VISIBLE : View.GONE);
        });
        view.findViewById(R.id.btn_save).setOnClickListener(v -> save());

        vm.getLoaded().observe(getViewLifecycleOwner(), p -> {
            if (p != null && !vm.isFormFilled()) {
                fill(p);
                vm.markFormFilled();
            }
        });
        vm.getLogo().observe(getViewLifecycleOwner(), bmp -> {
            if (bmp != null) ivLogo.setImageBitmap(bmp);
            else ivLogo.setImageResource(R.drawable.ic_dashboard);
            btnRemoveLogo.setVisibility(bmp != null ? View.VISIBLE : View.GONE);
        });
        vm.getMessage().observe(getViewLifecycleOwner(), e -> {
            String m = e.getIfNotHandled();
            if (m != null) Toast.makeText(requireContext(),
                    "signature_failed".equals(m) ? R.string.signature_failed : R.string.logo_failed, Toast.LENGTH_LONG).show();
        });
        vm.getSaveResult().observe(getViewLifecycleOwner(), e -> {
            RepoResult<Boolean> r = e.getIfNotHandled();
            if (r == null) return;
            if (r.isOk()) {
                Toast.makeText(requireContext(), R.string.profile_saved, Toast.LENGTH_SHORT).show();
                NavHostFragment.findNavController(this).navigateUp();
            } else {
                String msg = r.message == null ? getString(R.string.error_could_not_save) : r.message;
                if (msg.contains("Business name")) tilName.setError(msg);
                else if (msg.contains("Email")) tilEmail.setError(msg);
                else if (msg.contains("GSTIN")) tilGstin.setError(msg);
                else Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void fill(BusinessProfile p) {
        etName.setText(p.businessName);
        etAddress.setText(p.address);
        etPhone.setText(p.phone);
        etEmail.setText(p.email);
        etGstin.setText(p.gstin);
        etQuoteTerms.setText(p.defaultQuotationTerms);
        etInvoiceTerms.setText(p.defaultInvoiceTerms);
        etBank.setText(p.bankDetails);
    }

    private void save() {
        tilName.setError(null);
        tilEmail.setError(null);
        tilGstin.setError(null);
        BusinessProfile p = new BusinessProfile();
        p.businessName = text(etName);
        p.address = text(etAddress);
        p.phone = text(etPhone);
        p.email = text(etEmail);
        String gst = text(etGstin);
        p.gstin = gst.isEmpty() ? null : gst;
        p.defaultQuotationTerms = text(etQuoteTerms);
        p.defaultInvoiceTerms = text(etInvoiceTerms);
        p.bankDetails = text(etBank);
        if (p.businessName.isEmpty()) {
            tilName.setError(getString(R.string.error_required));
            etName.requestFocus();
            return;
        }
        vm.save(p);
    }

    private static String text(TextView tv) {
        return tv.getText() == null ? "" : tv.getText().toString().trim();
    }
}
