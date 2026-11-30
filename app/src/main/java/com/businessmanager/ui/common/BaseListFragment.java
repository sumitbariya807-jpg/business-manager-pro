package com.businessmanager.ui.common;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ConcatAdapter;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.businessmanager.R;
import com.businessmanager.adapters.HeaderAdapter;
import com.businessmanager.adapters.SimpleRowAdapter;
import com.businessmanager.viewmodel.ListViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared list screen (layout fragment_list_screen): search, New button, two chip rows,
 * a summary line, an optional header (chart) and an empty state.
 */
public abstract class BaseListFragment<T> extends Fragment {

    protected ListViewModel vm;
    protected SimpleRowAdapter<T> adapter;
    private HeaderAdapter headerAdapter;
    private RecyclerView recycler;
    private View emptyState, searchRow;
    private TextView emptyTitle, emptyBody, summary;
    private TextInputEditText search;
    private MaterialButton btnNew;
    private ChipGroup chipsPrimary, chipsSecondary;

    /** Build the row adapter. */
    protected abstract SimpleRowAdapter<T> createAdapter();

    /** Configure search, chips, New button, header; call {@link ListViewModel#init}. */
    protected abstract void configure(View view);

    /** Called with every new list; call {@link #showList} from here. */
    protected abstract void onList(List<T> list);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_list_screen, container, false);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        vm = new ViewModelProvider(this).get(ListViewModel.class);
        recycler = view.findViewById(R.id.rv_list);
        emptyState = view.findViewById(R.id.empty_state);
        emptyTitle = view.findViewById(R.id.empty_title);
        emptyBody = view.findViewById(R.id.empty_body);
        summary = view.findViewById(R.id.tv_summary);
        search = view.findViewById(R.id.et_search);
        searchRow = view.findViewById(R.id.search_row);
        btnNew = view.findViewById(R.id.btn_new);
        chipsPrimary = view.findViewById(R.id.chips_primary);
        chipsSecondary = view.findViewById(R.id.chips_secondary);
        btnNew.setVisibility(View.GONE);
        view.findViewById(R.id.scroll_primary).setVisibility(View.GONE);
        view.findViewById(R.id.scroll_secondary).setVisibility(View.GONE);

        adapter = createAdapter();
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);
        configure(view);
        if (headerAdapter != null) recycler.setAdapter(new ConcatAdapter(headerAdapter, adapter));
        vm.getItems().observe(getViewLifecycleOwner(), list -> {
            List<T> typed = new ArrayList<>();
            for (Object o : list) typed.add((T) o);
            onList(typed);
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        vm.reload(); // dates such as "today" or "overdue" may have changed
    }

    protected void search(@StringRes int hint) {
        ((TextInputLayout) requireView().findViewById(R.id.til_search)).setHint(getString(hint));
        search.setText(vm.getQuery());
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { vm.setQuery(s.toString()); }
        });
    }

    protected void hideSearch() {
        requireView().findViewById(R.id.til_search).setVisibility(View.GONE);
    }

    protected void newButton(@StringRes int text, Runnable action) {
        btnNew.setVisibility(View.VISIBLE);
        btnNew.setText(text);
        btnNew.setOnClickListener(v -> action.run());
    }

    protected void primaryChips(String[] labels) {
        requireView().findViewById(R.id.scroll_primary).setVisibility(View.VISIBLE);
        ChipHelper.setup(chipsPrimary, labels, vm.getPrimary(), vm::setPrimary);
    }

    protected void secondaryChips(String[] labels) {
        requireView().findViewById(R.id.scroll_secondary).setVisibility(View.VISIBLE);
        ChipHelper.setup(chipsSecondary, labels, vm.getSecondary(), vm::setSecondary);
    }

    /** Puts a view (e.g. a chart) above the list; it scrolls with the list. */
    protected void header(View v) {
        headerAdapter = new HeaderAdapter(v);
    }

    protected void setHeaderVisible(boolean visible) {
        if (headerAdapter != null) headerAdapter.setVisible(visible);
    }

    protected void hideSearchRowIfEmpty() {
        if (requireView().findViewById(R.id.til_search).getVisibility() == View.GONE
                && btnNew.getVisibility() == View.GONE) {
            searchRow.setVisibility(View.GONE);
        }
    }

    protected void showList(List<T> list, CharSequence summaryText, @DrawableRes int emptyIcon,
                            @StringRes int emptyTitleRes, @StringRes int emptyBodyRes) {
        adapter.submitList(list);
        boolean empty = list.isEmpty();
        boolean hasHeader = headerAdapter != null && headerAdapter.getItemCount() > 0;
        emptyState.setVisibility(empty && !hasHeader ? View.VISIBLE : View.GONE);
        recycler.setVisibility(empty && !hasHeader ? View.GONE : View.VISIBLE);
        summary.setText(summaryText);
        summary.setVisibility(summaryText == null || summaryText.length() == 0 ? View.GONE : View.VISIBLE);
        if (empty) {
            ((ImageView) emptyState.findViewById(R.id.empty_icon)).setImageResource(emptyIcon);
            emptyTitle.setText(emptyTitleRes);
            if (emptyBodyRes != 0) {
                emptyBody.setText(emptyBodyRes);
                emptyBody.setVisibility(View.VISIBLE);
            } else {
                emptyBody.setVisibility(View.GONE);
            }
        }
    }
}
