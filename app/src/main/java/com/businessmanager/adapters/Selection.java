package com.businessmanager.adapters;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Multi-select state for a list: long-press a row to start, tap rows to add/remove,
 * then act on the selected ids (e.g. delete). Pure Java (unit-tested).
 */
public final class Selection {

    public interface Listener {
        void onSelectionChanged(Selection s);
    }

    private final LinkedHashSet<Long> ids = new LinkedHashSet<>();
    private boolean active;
    private Listener listener;

    public void setListener(Listener l) {
        listener = l;
    }

    public boolean isActive() {
        return active;
    }

    public boolean isSelected(long id) {
        return ids.contains(id);
    }

    public int size() {
        return ids.size();
    }

    public List<Long> ids() {
        return new ArrayList<>(ids);
    }

    /** Long-press: enters selection mode with this row selected. */
    public void start(long id) {
        active = true;
        ids.add(id);
        changed();
    }

    /** Tap while selecting. Unselecting the last row leaves selection mode. */
    public void toggle(long id) {
        if (!ids.remove(id)) ids.add(id);
        if (ids.isEmpty()) active = false;
        changed();
    }

    /** Selects every id shown, or clears them all if they are already all selected. */
    public void toggleAll(Collection<Long> visible) {
        if (ids.containsAll(visible) && ids.size() == visible.size()) {
            ids.clear();
        } else {
            ids.clear();
            ids.addAll(visible);
        }
        active = !ids.isEmpty() || active;
        changed();
    }

    /** Drops ids that are no longer in the list (after a filter change or a delete). */
    public void retain(Collection<Long> visible) {
        if (ids.retainAll(visible)) changed();
    }

    public void clear() {
        boolean was = active || !ids.isEmpty();
        ids.clear();
        active = false;
        if (was) changed();
    }

    private void changed() {
        if (listener != null) listener.onSelectionChanged(this);
    }
}
