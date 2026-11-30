package com.businessmanager.ui.common;

import android.app.Application;
import android.view.View;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.businessmanager.R;
import com.businessmanager.utils.AppExecutors;
import com.businessmanager.utils.Attachments;
import com.businessmanager.viewmodel.RecordViewModel;

/**
 * The "Receipt / bill photo" row of a form: attach (Android Photo Picker, no permission
 * needed), view and remove. The current path is kept in the ViewModel so it survives rotation.
 * Create in onCreate(), then call {@link #bind} in onViewCreated().
 */
public final class AttachmentField {

    private static final String KEY = "attachment_path", KEY_ORIGINAL = "attachment_original";

    private final Fragment fragment;
    private final ActivityResultLauncher<PickVisualMediaRequest> picker;
    private RecordViewModel vm;
    private ImageView preview;
    private View btnView, btnRemove;
    private String prefix;
    private Runnable onChanged;

    public AttachmentField(Fragment fragment) {
        this.fragment = fragment;
        picker = fragment.registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
            if (uri == null || vm == null) return;
            Application app = fragment.requireActivity().getApplication();
            AppExecutors.run(() -> Attachments.importImage(app, uri, prefix), path -> {
                if (path == null) {
                    if (fragment.isAdded()) Toast.makeText(fragment.requireContext(), R.string.logo_failed, Toast.LENGTH_SHORT).show();
                    return;
                }
                set(path);
                if (onChanged != null) onChanged.run();
            });
        });
    }

    public void bind(View root, RecordViewModel vm, String prefix, Runnable onChanged) {
        this.vm = vm;
        this.prefix = prefix;
        this.onChanged = onChanged;
        preview = root.findViewById(R.id.iv_attachment);
        btnView = root.findViewById(R.id.btn_view_attachment);
        btnRemove = root.findViewById(R.id.btn_remove_attachment);
        root.findViewById(R.id.btn_attach).setOnClickListener(v -> picker.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build()));
        btnView.setOnClickListener(v -> {
            String p = getPath();
            if (p != null) Attachments.view(fragment.requireContext(), p);
        });
        preview.setOnClickListener(v -> btnView.performClick());
        btnRemove.setOnClickListener(v -> {
            set(null);
            if (onChanged != null) onChanged.run();
        });
        refresh();
    }

    /** The path saved in the database record (call once when the record loads). */
    public void setInitial(@Nullable String path) {
        if (vm.state.containsKey(KEY_ORIGINAL)) return;
        vm.state.put(KEY_ORIGINAL, path == null ? "" : path);
        vm.state.put(KEY, path == null ? "" : path);
        refresh();
    }

    @Nullable
    public String getPath() {
        Object p = vm.state.get(KEY);
        return p == null || ((String) p).isEmpty() ? null : (String) p;
    }

    /** After a successful save: delete the old photo if it was replaced or removed. */
    public void commitSaved() {
        Object original = vm.state.get(KEY_ORIGINAL);
        String now = getPath();
        if (original != null && !((String) original).isEmpty() && !original.equals(now)) {
            Attachments.delete((String) original);
        }
        vm.state.put(KEY_ORIGINAL, now == null ? "" : now);
    }

    private void set(@Nullable String path) {
        vm.state.put(KEY, path == null ? "" : path);
        refresh();
    }

    private void refresh() {
        String p = getPath();
        boolean has = p != null;
        preview.setVisibility(has ? View.VISIBLE : View.GONE);
        btnView.setVisibility(has ? View.VISIBLE : View.GONE);
        btnRemove.setVisibility(has ? View.VISIBLE : View.GONE);
        if (has) {
            AppExecutors.run(() -> Attachments.thumbnail(p, 200), bmp -> {
                if (bmp != null && fragment.isAdded()) preview.setImageBitmap(bmp);
            });
        }
    }
}
