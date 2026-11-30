package com.businessmanager.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.businessmanager.R;
import com.businessmanager.data.model.HistoryItem;
import com.businessmanager.ui.common.StatusStyle;
import com.businessmanager.utils.MoneyUtils;

/** Quotation / invoice / payment rows on the customer profile. */
public class TransactionAdapter extends ListAdapter<HistoryItem, TransactionAdapter.Holder> {

    public interface OnItemClick {
        void onClick(HistoryItem item);
    }

    private final OnItemClick listener;

    public TransactionAdapter(OnItemClick listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_transaction, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        HistoryItem it = getItem(position);
        int icon;
        switch (it.type) {
            case QUOTATION: icon = R.drawable.ic_quotation; break;
            case INVOICE: icon = R.drawable.ic_invoice; break;
            case PAYMENT:
            default: icon = R.drawable.ic_payment; break;
        }
        h.icon.setImageResource(icon);
        h.title.setText(it.number);
        h.subtitle.setText(it.subtitle);
        h.amount.setText(it.type == HistoryItem.Type.PAYMENT
                ? "+ " + MoneyUtils.format(it.amountPaise) : MoneyUtils.format(it.amountPaise));
        StatusStyle.apply(h.status, it.status, it.tone);
        h.itemView.setOnClickListener(v -> listener.onClick(it));
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView title, subtitle, amount, status;

        Holder(View v) {
            super(v);
            icon = v.findViewById(R.id.iv_type);
            title = v.findViewById(R.id.tv_title);
            subtitle = v.findViewById(R.id.tv_subtitle);
            amount = v.findViewById(R.id.tv_amount);
            status = v.findViewById(R.id.tv_status);
        }
    }

    private static final DiffUtil.ItemCallback<HistoryItem> DIFF = new DiffUtil.ItemCallback<HistoryItem>() {
        @Override
        public boolean areItemsTheSame(@NonNull HistoryItem a, @NonNull HistoryItem b) {
            return a.key().equals(b.key());
        }

        @Override
        public boolean areContentsTheSame(@NonNull HistoryItem a, @NonNull HistoryItem b) {
            return a.sameContent(b);
        }
    };
}
