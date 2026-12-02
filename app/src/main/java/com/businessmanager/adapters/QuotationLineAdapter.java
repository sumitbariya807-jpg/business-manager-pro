package com.businessmanager.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.businessmanager.R;
import com.businessmanager.data.entity.QuotationItem;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.utils.QuantityUtils;
import com.google.android.material.checkbox.MaterialCheckBox;

import java.util.ArrayList;
import java.util.List;

/**
 * Item rows for the quotation editor (editable: tap to edit, 🗑 to remove, ⋮ to move)
 * and the detail screen (read-only, but optional upgrades can still be ticked).
 */
public class QuotationLineAdapter extends RecyclerView.Adapter<QuotationLineAdapter.Holder> {

    public interface Listener {
        void onEdit(int index);

        void onMore(int index, View anchor);

        void onSelectedChanged(int index, boolean selected);

        /** The 🗑 button on an editable row. */
        default void onDelete(int index) {
        }
    }

    private final boolean editable;
    private final Listener listener;
    private List<QuotationItem> items = new ArrayList<>();
    private boolean selectionEnabled = true;

    public QuotationLineAdapter(boolean editable, Listener listener) {
        this.editable = editable;
        this.listener = listener;
    }

    public void setItems(List<QuotationItem> list) {
        items = list == null ? new ArrayList<>() : list;
        notifyDataSetChanged();
    }

    /** Disable the "selected" checkbox (e.g. quotation already converted). */
    public void setSelectionEnabled(boolean enabled) {
        selectionEnabled = enabled;
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_quotation_line, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        QuotationItem it = items.get(position);
        h.name.setText(it.itemName);
        String calc = QuantityUtils.formatMilliGrouped(it.quantityMilli) + " " + it.unit + " × "
                + MoneyUtils.format(it.ratePaise) + (it.days > 1 ? " × " + it.days + " days" : "");
        if (it.description != null && !it.description.isEmpty()) calc += "\n" + it.description;
        h.calc.setText(calc);
        h.amount.setText(MoneyUtils.format(com.businessmanager.utils.BillCalculator.amount(it.quantityMilli, it.ratePaise, it.days)));
        h.optionalLabel.setVisibility(it.isOptional ? View.VISIBLE : View.GONE);
        h.amount.setAlpha(it.isOptional && !it.isSelected ? 0.5f : 1f);

        h.include.setOnCheckedChangeListener(null);
        h.include.setVisibility(it.isOptional ? View.VISIBLE : View.GONE);
        h.include.setChecked(it.isSelected);
        h.include.setEnabled(selectionEnabled);
        h.include.setOnCheckedChangeListener((b, checked) -> {
            int pos = h.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) listener.onSelectedChanged(pos, checked);
        });

        h.delete.setVisibility(editable ? View.VISIBLE : View.GONE);
        h.delete.setOnClickListener(v -> {
            int pos = h.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) listener.onDelete(pos);
        });
        h.more.setVisibility(editable ? View.VISIBLE : View.GONE);
        h.more.setOnClickListener(v -> {
            int pos = h.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) listener.onMore(pos, v);
        });
        h.itemView.setOnClickListener(editable ? v -> {
            int pos = h.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) listener.onEdit(pos);
        } : null);
        h.itemView.setClickable(editable);
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView optionalLabel, name, calc, amount;
        final ImageButton more, delete;
        final MaterialCheckBox include;

        Holder(View v) {
            super(v);
            optionalLabel = v.findViewById(R.id.tv_optional_label);
            name = v.findViewById(R.id.tv_name);
            calc = v.findViewById(R.id.tv_calc);
            amount = v.findViewById(R.id.tv_amount);
            more = v.findViewById(R.id.btn_more);
            delete = v.findViewById(R.id.btn_delete_line);
            include = v.findViewById(R.id.cb_include);
        }
    }
}
