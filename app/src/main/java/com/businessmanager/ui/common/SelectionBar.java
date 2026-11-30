package com.businessmanager.ui.common;

import android.app.Application;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.fragment.app.Fragment;

import com.businessmanager.R;
import com.businessmanager.adapters.Selection;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.utils.AppExecutors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * The bar shown above a list while rows are selected (long-press a row to start):
 * ✕ close · "3 selected" · Select all · Delete. Back also leaves selection mode.
 */
public final class SelectionBar {

    /** Deletes one record (runs on the database thread). */
    public interface DeleteOne {
        RepoResult<?> delete(long id);
    }

    /** A short name for a record in messages, e.g. its number. */
    public interface LabelOf {
        String label(long id);
    }

    public interface VisibleIds {
        List<Long> ids();
    }

    public interface AfterDelete {
        void deleted(List<Long> ids);
    }

    private final Fragment fragment;
    private final Selection selection;
    private final View bar, hideWhileSelecting;
    private final TextView count;
    private final OnBackPressedCallback back;

    /**
     * @param refresh redraws the list rows (to show or hide the check marks)
     */
    public SelectionBar(Fragment fragment, View root, Selection selection, Runnable refresh, VisibleIds visible,
                        String pluralName, DeleteOne deleteOne, LabelOf labelOf, AfterDelete afterDelete) {
        this.fragment = fragment;
        this.selection = selection;
        bar = root.findViewById(R.id.selection_bar);
        hideWhileSelecting = root.findViewById(R.id.search_row);
        count = bar.findViewById(R.id.tv_selection_count);
        back = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                selection.clear();
            }
        };
        fragment.requireActivity().getOnBackPressedDispatcher().addCallback(fragment.getViewLifecycleOwner(), back);
        bar.findViewById(R.id.btn_selection_close).setOnClickListener(v -> selection.clear());
        bar.findViewById(R.id.btn_select_all).setOnClickListener(v -> selection.toggleAll(visible.ids()));
        bar.findViewById(R.id.btn_delete_selected).setOnClickListener(v ->
                confirmDelete(pluralName, deleteOne, labelOf, afterDelete));
        selection.setListener(s -> {
            update();
            refresh.run();
        });
        update();
    }

    private void update() {
        boolean on = selection.isActive();
        bar.setVisibility(on ? View.VISIBLE : View.GONE);
        if (hideWhileSelecting != null) hideWhileSelecting.setVisibility(on ? View.GONE : View.VISIBLE);
        count.setText(fragment.getString(R.string.selected_count, selection.size()));
        bar.findViewById(R.id.btn_delete_selected).setEnabled(selection.size() > 0);
        back.setEnabled(on);
    }

    private void confirmDelete(String pluralName, DeleteOne deleteOne, LabelOf labelOf, AfterDelete afterDelete) {
        List<Long> ids = selection.ids();
        if (ids.isEmpty()) return;
        new MaterialAlertDialogBuilder(fragment.requireContext())
                .setTitle(fragment.getString(R.string.delete_selected_title, ids.size(), pluralName))
                .setMessage(R.string.delete_selected_body)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_delete, (d, w) -> run(ids, deleteOne, labelOf, afterDelete))
                .show();
    }

    private void run(List<Long> ids, DeleteOne deleteOne, LabelOf labelOf, AfterDelete afterDelete) {
        // Labels are read now, on the main thread, while the rows are still in the list.
        List<String> labels = new ArrayList<>();
        for (long id : ids) labels.add(labelOf.label(id));
        Application app = fragment.requireActivity().getApplication();
        AppExecutors.run(() -> {
            List<Long> deleted = new ArrayList<>();
            StringBuilder failed = new StringBuilder();
            for (int i = 0; i < ids.size(); i++) {
                RepoResult<?> r = deleteOne.delete(ids.get(i));
                if (r.isOk()) deleted.add(ids.get(i));
                else failed.append("• ").append(labels.get(i)).append(": ").append(r.message).append('\n');
            }
            return new Object[]{deleted, failed.toString().trim()};
        }, result -> {
            @SuppressWarnings("unchecked") List<Long> deleted = (List<Long>) result[0];
            String failed = (String) result[1];
            if (afterDelete != null && !deleted.isEmpty()) afterDelete.deleted(deleted);
            selection.clear();
            if (!fragment.isAdded()) return;
            if (failed.isEmpty()) {
                Toast.makeText(app, fragment.getString(R.string.deleted_count, deleted.size()), Toast.LENGTH_SHORT).show();
            } else {
                new MaterialAlertDialogBuilder(fragment.requireContext())
                        .setTitle(fragment.getString(R.string.deleted_count, deleted.size()))
                        .setMessage(fragment.getString(R.string.not_deleted_list, failed))
                        .setPositiveButton(android.R.string.ok, null)
                        .show();
            }
        });
    }
}
