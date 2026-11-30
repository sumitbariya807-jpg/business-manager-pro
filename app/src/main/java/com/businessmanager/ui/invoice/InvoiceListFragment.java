package com.businessmanager.ui.invoice;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.businessmanager.R;
import com.businessmanager.adapters.SimpleRowAdapter;
import com.businessmanager.data.entity.InvoiceStatus;
import com.businessmanager.data.model.InvoiceListItem;
import com.businessmanager.ui.common.ChipHelper;
import com.businessmanager.ui.common.InvoiceStatusUi;
import com.businessmanager.ui.document.DocumentEditFragment;
import com.businessmanager.utils.Formatters;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.viewmodel.InvoiceListViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.time.LocalDate;
import java.util.List;

/** Invoices tab: search, status filter (incl. Overdue), period filter, totals. */
public class InvoiceListFragment extends Fragment {

    private InvoiceListViewModel vm;
    private SimpleRowAdapter<InvoiceListItem> adapter;
    private View emptyState;
    private TextView emptyTitle, emptyBody, summary;
    private RecyclerView recycler;
    private final com.businessmanager.adapters.Selection selection = new com.businessmanager.adapters.Selection();
    private List<InvoiceListItem> current = new java.util.ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_list_screen, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        vm = new ViewModelProvider(this).get(InvoiceListViewModel.class);
        recycler = view.findViewById(R.id.rv_list);
        emptyState = view.findViewById(R.id.empty_state);
        emptyTitle = view.findViewById(R.id.empty_title);
        emptyBody = view.findViewById(R.id.empty_body);
        summary = view.findViewById(R.id.tv_summary);
        ((ImageView) view.findViewById(R.id.empty_icon)).setImageResource(R.drawable.ic_invoice);
        ((TextInputLayout) view.findViewById(R.id.til_search)).setHint(getString(R.string.hint_search_invoices));
        MaterialButton btnNew = view.findViewById(R.id.btn_new);
        btnNew.setText(R.string.new_invoice);
        btnNew.setOnClickListener(v -> NavHostFragment.findNavController(this).navigate(R.id.invoiceEditFragment));

        long today = LocalDate.now().toEpochDay();
        adapter = new SimpleRowAdapter<>(i -> i.id,
                i -> i.invoiceNumber + i.customerName + i.status + i.totalPaise + i.amountPaidPaise + i.dueDate,
                (i, row) -> {
                    InvoiceStatus s = InvoiceListViewModel.effective(i, today);
                    row.title(i.customerName)
                            .line2(i.invoiceNumber + " · " + Formatters.date(i.invoiceDate) + " · Due " + Formatters.date(i.dueDate))
                            .line3(s == InvoiceStatus.PARTIALLY_PAID || s == InvoiceStatus.OVERDUE
                                    ? "Received " + MoneyUtils.format(i.amountPaidPaise) + " · Balance " + MoneyUtils.format(i.balancePaise())
                                    : null)
                            .amount(MoneyUtils.format(i.totalPaise))
                            .status(InvoiceStatusUi.label(requireContext(), s, i.dueDate, today), InvoiceStatusUi.tone(s))
                            .faded(s == InvoiceStatus.CANCELLED);
                },
                i -> open(i.id));
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);

        // Long-press an invoice to select several and delete them.
        adapter.setSelection(selection, i -> i.id);
        android.app.Application app = requireActivity().getApplication();
        com.businessmanager.data.repository.InvoiceRepository repo = new com.businessmanager.data.repository.InvoiceRepository(app);
        new com.businessmanager.ui.common.SelectionBar(this, view, selection, adapter::notifyDataSetChanged,
                () -> {
                    List<Long> ids = new java.util.ArrayList<>();
                    for (InvoiceListItem i : current) ids.add(i.id);
                    return ids;
                },
                getString(R.string.plural_invoices), repo::deleteSync,
                id -> {
                    for (InvoiceListItem i : current) if (i.id == id) return i.invoiceNumber;
                    return "#" + id;
                },
                ids -> {
                    for (long id : ids) com.businessmanager.notifications.NotificationHelper.cancelForInvoice(app, id);
                });

        TextInputEditText search = view.findViewById(R.id.et_search);
        search.setText(vm.getQuery());
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { vm.setQuery(s.toString()); }
        });
        ChipHelper.setup((ChipGroup) view.findViewById(R.id.chips_primary), new String[]{
                getString(R.string.filter_all), getString(R.string.status_unpaid), getString(R.string.status_partially_paid),
                getString(R.string.status_overdue), getString(R.string.status_paid), getString(R.string.status_draft),
                getString(R.string.status_cancelled)}, vm.getStatusIndex(), vm::setStatusIndex);
        ChipHelper.setup((ChipGroup) view.findViewById(R.id.chips_secondary), new String[]{
                getString(R.string.period_all_time), getString(R.string.filter_this_month),
                getString(R.string.filter_last_month), getString(R.string.filter_financial_year)},
                vm.getPeriodIndex(), vm::setPeriodIndex);

        vm.getInvoices().observe(getViewLifecycleOwner(), this::render);
    }

    private void render(List<InvoiceListItem> list) {
        current = list == null ? new java.util.ArrayList<>() : list;
        List<Long> visible = new java.util.ArrayList<>();
        for (InvoiceListItem i : current) visible.add(i.id);
        selection.retain(visible);
        adapter.submitList(list);
        boolean empty = list == null || list.isEmpty();
        emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        recycler.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) {
            summary.setText("");
            emptyTitle.setText(vm.isFiltered() ? R.string.empty_invoices_filtered : R.string.empty_invoices_title);
            emptyBody.setText(R.string.empty_invoices_body);
            emptyBody.setVisibility(vm.isFiltered() ? View.GONE : View.VISIBLE);
            return;
        }
        long total = 0, pending = 0;
        for (InvoiceListItem i : list) {
            if (i.status == InvoiceStatus.CANCELLED || i.status == InvoiceStatus.DRAFT) continue;
            total += i.totalPaise;
            pending += Math.max(0, i.balancePaise());
        }
        summary.setText(getString(R.string.invoice_count, list.size(), MoneyUtils.format(total), MoneyUtils.format(pending))
                + "\n" + getString(R.string.long_press_hint));
    }

    private void open(long id) {
        Bundle b = new Bundle();
        b.putLong(DocumentEditFragment.ARG_INVOICE_ID, id);
        NavHostFragment.findNavController(this).navigate(R.id.invoiceDetailFragment, b);
    }
}
