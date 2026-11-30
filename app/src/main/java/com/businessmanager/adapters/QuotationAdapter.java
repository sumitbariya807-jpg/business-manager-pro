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
import com.businessmanager.data.entity.QuotationStatus;
import com.businessmanager.data.model.HistoryItem;
import com.businessmanager.data.model.QuotationListItem;
import com.businessmanager.ui.common.StatusStyle;
import com.businessmanager.utils.Formatters;
import com.businessmanager.utils.MoneyUtils;

import java.util.Objects;

public class QuotationAdapter extends ListAdapter<QuotationListItem, QuotationAdapter.Holder> {

    public interface OnClick {
        void onClick(QuotationListItem q);
    }

    private final OnClick listener;
    private Selection selection;

    /** Turns on multi-select (long-press to start). */
    public void setSelection(Selection s) {
        selection = s;
    }

    public QuotationAdapter(OnClick listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_quotation, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        QuotationListItem q = getItem(position);
        h.customer.setText(q.customerName);
        h.number.setText(q.quotationNumber + " · " + Formatters.date(q.quotationDate));
        h.project.setText(q.projectName);
        h.project.setVisibility(q.projectName == null ? View.GONE : View.VISIBLE);
        h.amount.setText(MoneyUtils.format(q.grandTotalPaise));
        statusPill(h.status, q.status, q.invoiceNumber);
        if (selection == null) {
            h.itemView.setOnClickListener(v -> listener.onClick(q));
            return;
        }
        SelectableRows.bind(h.itemView, selection.isActive(), selection.isSelected(q.id));
        h.itemView.setOnClickListener(v -> {
            if (selection.isActive()) selection.toggle(q.id);
            else listener.onClick(q);
        });
        h.itemView.setOnLongClickListener(v -> {
            if (selection.isActive()) selection.toggle(q.id);
            else selection.start(q.id);
            return true;
        });
    }

    /** Shared with the detail screen. */
    public static void statusPill(TextView pill, QuotationStatus status, String invoiceNumber) {
        if (invoiceNumber != null) {
            StatusStyle.apply(pill, "Invoiced", HistoryItem.Tone.INFO);
        } else if (status == QuotationStatus.ACCEPTED) {
            StatusStyle.apply(pill, "Accepted", HistoryItem.Tone.POSITIVE);
        } else if (status == QuotationStatus.REJECTED) {
            StatusStyle.apply(pill, "Rejected", HistoryItem.Tone.NEGATIVE);
        } else {
            StatusStyle.apply(pill, "Pending", HistoryItem.Tone.WARNING);
        }
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView customer, number, project, amount, status;

        Holder(View v) {
            super(v);
            customer = v.findViewById(R.id.tv_customer);
            number = v.findViewById(R.id.tv_number);
            project = v.findViewById(R.id.tv_project);
            amount = v.findViewById(R.id.tv_amount);
            status = v.findViewById(R.id.tv_status);
        }
    }

    private static final DiffUtil.ItemCallback<QuotationListItem> DIFF = new DiffUtil.ItemCallback<QuotationListItem>() {
        @Override
        public boolean areItemsTheSame(@NonNull QuotationListItem a, @NonNull QuotationListItem b) {
            return a.id == b.id;
        }

        @Override
        public boolean areContentsTheSame(@NonNull QuotationListItem a, @NonNull QuotationListItem b) {
            return Objects.equals(a.quotationNumber, b.quotationNumber) && Objects.equals(a.customerName, b.customerName)
                    && a.quotationDate == b.quotationDate && Objects.equals(a.projectName, b.projectName)
                    && a.status == b.status && a.grandTotalPaise == b.grandTotalPaise
                    && Objects.equals(a.invoiceNumber, b.invoiceNumber);
        }
    };
}
