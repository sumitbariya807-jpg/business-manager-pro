package com.businessmanager.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.businessmanager.R;
import com.businessmanager.data.model.CustomerSummary;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.utils.PhoneUtils;

import java.util.Objects;

/** Customer list rows: avatar, name, company/phone, and outstanding amount. */
public class CustomerAdapter extends ListAdapter<CustomerSummary, CustomerAdapter.Holder> {

    public interface OnCustomerClick {
        void onClick(CustomerSummary customer);
    }

    private final OnCustomerClick listener;

    public CustomerAdapter(OnCustomerClick listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_customer, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        CustomerSummary c = getItem(position);
        h.avatar.setText(PhoneUtils.initials(c.name));
        h.name.setText(c.name);
        StringBuilder sub = new StringBuilder();
        if (c.companyName != null) sub.append(c.companyName);
        if (!c.phone.isEmpty()) {
            if (sub.length() > 0) sub.append(" · ");
            sub.append(c.phone);
        }
        if (c.isArchived) {
            if (sub.length() > 0) sub.append(" · ");
            sub.append(h.itemView.getContext().getString(R.string.label_archived));
        }
        h.subtitle.setText(sub);
        h.itemView.setAlpha(c.isArchived ? 0.6f : 1f);

        if (c.outstandingPaise > 0) {
            h.amount.setText(MoneyUtils.format(c.outstandingPaise));
            h.amount.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.bm_negative));
            h.amountLabel.setText(R.string.label_outstanding);
        } else {
            h.amount.setText(MoneyUtils.format(c.totalInvoicedPaise));
            h.amount.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.bm_on_surface));
            h.amountLabel.setText(R.string.label_settled);
        }
        h.itemView.setOnClickListener(v -> listener.onClick(c));
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView avatar, name, subtitle, amount, amountLabel;

        Holder(View v) {
            super(v);
            avatar = v.findViewById(R.id.tv_avatar);
            name = v.findViewById(R.id.tv_name);
            subtitle = v.findViewById(R.id.tv_subtitle);
            amount = v.findViewById(R.id.tv_amount);
            amountLabel = v.findViewById(R.id.tv_amount_label);
        }
    }

    private static final DiffUtil.ItemCallback<CustomerSummary> DIFF = new DiffUtil.ItemCallback<CustomerSummary>() {
        @Override
        public boolean areItemsTheSame(@NonNull CustomerSummary a, @NonNull CustomerSummary b) {
            return a.id == b.id;
        }

        @Override
        public boolean areContentsTheSame(@NonNull CustomerSummary a, @NonNull CustomerSummary b) {
            return Objects.equals(a.name, b.name) && Objects.equals(a.phone, b.phone)
                    && Objects.equals(a.companyName, b.companyName) && a.isArchived == b.isArchived
                    && a.totalInvoicedPaise == b.totalInvoicedPaise && a.outstandingPaise == b.outstandingPaise;
        }
    };
}
