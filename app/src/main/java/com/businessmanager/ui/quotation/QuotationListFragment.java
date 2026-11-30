package com.businessmanager.ui.quotation;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.businessmanager.R;
import com.businessmanager.adapters.QuotationAdapter;
import com.businessmanager.data.entity.QuotationStatus;
import com.businessmanager.data.model.QuotationListItem;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.viewmodel.QuotationListViewModel;
import com.businessmanager.viewmodel.QuotationListViewModel.Period;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;

/** Quotations tab: search, status and period filters, list of quotations. */
public class QuotationListFragment extends Fragment {

    public static final String ARG_QUOTATION_ID = "quotationId";

    private QuotationListViewModel viewModel;
    private QuotationAdapter adapter;
    private View emptyState;
    private TextView emptyTitle, emptyBody, summary;
    private RecyclerView recycler;
    private final com.businessmanager.adapters.Selection selection = new com.businessmanager.adapters.Selection();
    private List<QuotationListItem> current = new java.util.ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_quotation_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(QuotationListViewModel.class);

        recycler = view.findViewById(R.id.rv_quotations);
        emptyState = view.findViewById(R.id.empty_state);
        emptyTitle = view.findViewById(R.id.empty_title);
        emptyBody = view.findViewById(R.id.empty_body);
        summary = view.findViewById(R.id.tv_summary);

        adapter = new QuotationAdapter(q -> openDetail(q.id));
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);

        // Long-press a quotation to select several and delete them.
        adapter.setSelection(selection);
        com.businessmanager.data.repository.QuotationRepository repo =
                new com.businessmanager.data.repository.QuotationRepository(requireActivity().getApplication());
        new com.businessmanager.ui.common.SelectionBar(this, view, selection, adapter::notifyDataSetChanged,
                () -> {
                    List<Long> ids = new java.util.ArrayList<>();
                    for (QuotationListItem q : current) ids.add(q.id);
                    return ids;
                },
                getString(R.string.plural_quotations), repo::deleteSync,
                id -> {
                    for (QuotationListItem q : current) if (q.id == id) return q.quotationNumber;
                    return "#" + id;
                }, null);

        view.findViewById(R.id.btn_new).setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.quotationEditFragment));

        TextInputEditText search = view.findViewById(R.id.et_search);
        search.setText(viewModel.getQuery());
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                viewModel.setQuery(s.toString());
            }
        });

        ChipGroup status = view.findViewById(R.id.chips_status);
        status.check(statusChip(viewModel.getStatus()));
        status.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            viewModel.setStatus(id == R.id.chip_status_pending ? QuotationStatus.PENDING.name()
                    : id == R.id.chip_status_accepted ? QuotationStatus.ACCEPTED.name()
                    : id == R.id.chip_status_rejected ? QuotationStatus.REJECTED.name() : "");
        });

        ChipGroup period = view.findViewById(R.id.chips_period);
        period.check(periodChip(viewModel.getPeriod()));
        period.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            viewModel.setPeriod(id == R.id.chip_period_month ? Period.THIS_MONTH
                    : id == R.id.chip_period_last_month ? Period.LAST_MONTH
                    : id == R.id.chip_period_fy ? Period.FINANCIAL_YEAR : Period.ALL);
        });

        viewModel.getQuotations().observe(getViewLifecycleOwner(), this::render);
    }

    private static int statusChip(String s) {
        if (QuotationStatus.PENDING.name().equals(s)) return R.id.chip_status_pending;
        if (QuotationStatus.ACCEPTED.name().equals(s)) return R.id.chip_status_accepted;
        if (QuotationStatus.REJECTED.name().equals(s)) return R.id.chip_status_rejected;
        return R.id.chip_status_all;
    }

    private static int periodChip(Period p) {
        switch (p) {
            case THIS_MONTH: return R.id.chip_period_month;
            case LAST_MONTH: return R.id.chip_period_last_month;
            case FINANCIAL_YEAR: return R.id.chip_period_fy;
            case ALL:
            default: return R.id.chip_period_all;
        }
    }

    private void render(List<QuotationListItem> list) {
        current = list == null ? new java.util.ArrayList<>() : list;
        List<Long> visible = new java.util.ArrayList<>();
        for (QuotationListItem q : current) visible.add(q.id);
        selection.retain(visible);
        adapter.submitList(list);
        boolean empty = list == null || list.isEmpty();
        emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        recycler.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) {
            summary.setText("");
            if (viewModel.isFiltered()) {
                emptyTitle.setText(R.string.empty_quotations_filtered);
                emptyBody.setVisibility(View.GONE);
            } else {
                emptyTitle.setText(R.string.empty_quotations_title);
                emptyBody.setText(R.string.empty_quotations_body);
                emptyBody.setVisibility(View.VISIBLE);
            }
            return;
        }
        long total = 0;
        for (QuotationListItem q : list) total += q.grandTotalPaise;
        summary.setText(getString(R.string.quotation_count, list.size(), MoneyUtils.format(total))
                + "\n" + getString(R.string.long_press_hint));
    }

    private void openDetail(long id) {
        Bundle args = new Bundle();
        args.putLong(ARG_QUOTATION_ID, id);
        NavHostFragment.findNavController(this).navigate(R.id.quotationDetailFragment, args);
    }
}
