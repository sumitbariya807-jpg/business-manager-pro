package com.businessmanager.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import java.util.ArrayList;
import java.util.List;

/**
 * Generic list state for list screens: search text + two chip filters.
 * The screen supplies a STATIC {@link Source} (so this ViewModel never holds on to a destroyed
 * screen) and an optional {@link PostFilter} for filters that are calculated in memory.
 */
public class ListViewModel extends AndroidViewModel {

    /** Current filter values. {@code extra} is a free third filter (e.g. expense category, -1 = all). */
    public static final class Filters {
        public final String query;
        public final int primary, secondary, extra;

        Filters(String query, int primary, int secondary, int extra) {
            this.query = query;
            this.primary = primary;
            this.secondary = secondary;
            this.extra = extra;
        }
    }

    public interface Source {
        LiveData<? extends List<?>> load(Application app, Filters f);
    }

    public interface PostFilter {
        List<Object> filter(List<?> raw, Filters f);
    }

    private final MediatorLiveData<List<Object>> items = new MediatorLiveData<>();
    private LiveData<? extends List<?>> current;
    private List<?> lastRaw = new ArrayList<>();
    private Source source;
    private PostFilter postFilter;
    /** Which filter values the database query depends on (others are applied in memory). */
    private boolean queryInSource = true, primaryInSource = true, secondaryInSource = true;

    private String query = "";
    private int primary, secondary, extra = -1;

    public ListViewModel(@NonNull Application app) {
        super(app);
    }

    /** Called by the screen every time; only the first call takes effect. */
    public void init(Source source, PostFilter postFilter, int defaultPrimary, int defaultSecondary,
                     boolean queryInSource, boolean primaryInSource, boolean secondaryInSource) {
        if (this.source != null) return;
        this.source = source;
        this.postFilter = postFilter;
        this.primary = defaultPrimary;
        this.secondary = defaultSecondary;
        this.queryInSource = queryInSource;
        this.primaryInSource = primaryInSource;
        this.secondaryInSource = secondaryInSource;
        reload();
    }

    public LiveData<List<Object>> getItems() { return items; }
    public String getQuery() { return query; }
    public int getPrimary() { return primary; }
    public int getSecondary() { return secondary; }

    public void setQuery(String q) {
        String c = q == null ? "" : q.trim();
        if (c.equals(query)) return;
        query = c;
        if (queryInSource) reload(); else publish();
    }

    public void setPrimary(int p) {
        if (p == primary) return;
        primary = p;
        if (primaryInSource) reload(); else publish();
    }

    public int getExtra() { return extra; }

    /** Changing the extra filter always re-runs the query. */
    public void setExtra(int e) {
        if (e == extra) return;
        extra = e;
        reload();
    }

    private Filters filters() {
        return new Filters(query, primary, secondary, extra);
    }

    public void setSecondary(int s) {
        if (s == secondary) return;
        secondary = s;
        if (secondaryInSource) reload(); else publish();
    }

    /** Re-runs the query (e.g. after "today" changed or a record was edited elsewhere). */
    public void reload() {
        if (source == null) return;
        if (current != null) items.removeSource(current);
        current = source.load(getApplication(), filters());
        items.addSource(current, list -> {
            lastRaw = list == null ? new ArrayList<>() : list;
            publish();
        });
    }

    private void publish() {
        if (postFilter != null) {
            items.setValue(postFilter.filter(lastRaw, filters()));
        } else {
            items.setValue(new ArrayList<>(lastRaw));
        }
    }
}
