package com.businessmanager.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.businessmanager.R;
import com.businessmanager.data.model.HistoryItem;
import com.businessmanager.ui.common.StatusStyle;

import java.util.Objects;

/**
 * One adapter for every simple list (invoices, payments, expenses, purchases, suppliers,
 * inventory, pending payments). Each screen only supplies a {@link Binder} that fills a {@link Row}.
 */
public class SimpleRowAdapter<T> extends ListAdapter<T, SimpleRowAdapter.Row> {

    public interface Binder<T> {
        void bind(T item, Row row);
    }

    public interface Key<T> {
        Object key(T item);
    }

    public interface OnClick<T> {
        void onClick(T item);
    }

    private final Binder<T> binder;
    private final OnClick<T> onClick;
    private OnClick<T> onLongClick;
    private Selection selection;
    private IdOf<T> idOf;

    public interface IdOf<T> {
        long id(T item);
    }

    /**
     * @param key     stable identity of an item (usually its database id)
     * @param content anything that changes when the row should be redrawn (usually a summary string)
     */
    public SimpleRowAdapter(Key<T> key, Key<T> content, Binder<T> binder, OnClick<T> onClick) {
        super(new DiffUtil.ItemCallback<T>() {
            @Override
            public boolean areItemsTheSame(@NonNull T a, @NonNull T b) {
                return Objects.equals(key.key(a), key.key(b));
            }

            @Override
            public boolean areContentsTheSame(@NonNull T a, @NonNull T b) {
                return Objects.equals(content.key(a), content.key(b));
            }
        });
        this.binder = binder;
        this.onClick = onClick;
    }

    public void setOnLongClick(OnClick<T> l) {
        onLongClick = l;
    }

    /** Turns on multi-select: long-press starts it, then taps add/remove rows. */
    public void setSelection(Selection selection, IdOf<T> idOf) {
        this.selection = selection;
        this.idOf = idOf;
    }

    @NonNull
    @Override
    public Row onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Row(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_row, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Row row, int position) {
        T item = getItem(position);
        row.reset();
        binder.bind(item, row);
        if (selection != null) {
            long id = idOf.id(item);
            SelectableRows.bind(row.itemView, selection.isActive(), selection.isSelected(id));
            row.itemView.setOnClickListener(v -> {
                if (selection.isActive()) selection.toggle(id);
                else if (onClick != null) onClick.onClick(item);
            });
            row.itemView.setOnLongClickListener(v -> {
                if (selection.isActive()) selection.toggle(id);
                else selection.start(id);
                return true;
            });
            return;
        }
        row.itemView.setOnClickListener(v -> {
            if (onClick != null) onClick.onClick(item);
        });
        row.itemView.setOnLongClickListener(v -> {
            if (onLongClick == null) return false;
            onLongClick.onClick(item);
            return true;
        });
    }

    /** The views of one row, with null-safe setters (a null or empty text hides the line). */
    public static final class Row extends RecyclerView.ViewHolder {
        final TextView title, line2, line3, amount, amountLabel, status;

        Row(View v) {
            super(v);
            title = v.findViewById(R.id.row_title);
            line2 = v.findViewById(R.id.row_line2);
            line3 = v.findViewById(R.id.row_line3);
            amount = v.findViewById(R.id.row_amount);
            amountLabel = v.findViewById(R.id.row_amount_label);
            status = v.findViewById(R.id.row_status);
        }

        void reset() {
            itemView.setAlpha(1f);
            amount.setTextColor(androidx.core.content.ContextCompat.getColor(itemView.getContext(), R.color.bm_on_surface));
        }

        public Row title(CharSequence s) { set(title, s); return this; }
        public Row line2(CharSequence s) { set(line2, s); return this; }
        public Row line3(CharSequence s) { set(line3, s); return this; }
        public Row amount(CharSequence s) { set(amount, s); return this; }
        public Row amountLabel(CharSequence s) { set(amountLabel, s); return this; }

        public Row amountColor(int colorRes) {
            amount.setTextColor(androidx.core.content.ContextCompat.getColor(itemView.getContext(), colorRes));
            return this;
        }

        public Row status(String text, HistoryItem.Tone tone) {
            if (text == null || text.isEmpty()) {
                status.setVisibility(View.GONE);
            } else {
                status.setVisibility(View.VISIBLE);
                StatusStyle.apply(status, text, tone);
            }
            return this;
        }

        public Row faded(boolean f) {
            itemView.setAlpha(f ? 0.55f : 1f);
            return this;
        }

        private static void set(TextView tv, CharSequence s) {
            boolean show = s != null && s.length() > 0;
            tv.setVisibility(show ? View.VISIBLE : View.GONE);
            tv.setText(show ? s : "");
        }
    }
}
