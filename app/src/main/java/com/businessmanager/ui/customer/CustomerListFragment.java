package com.businessmanager.ui.customer;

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
import com.businessmanager.adapters.CustomerAdapter;
import com.businessmanager.data.model.CustomerSummary;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.viewmodel.CustomerListViewModel;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;

/** All customers with search by name, phone or building, and their outstanding balances. */
public class CustomerListFragment extends Fragment {

    public static final String ARG_CUSTOMER_ID = "customerId";

    private CustomerListViewModel viewModel;
    private CustomerAdapter adapter;
    private TextView tvSummary, emptyTitle, emptyBody;
    private View emptyState;
    private RecyclerView recycler;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_customer_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(CustomerListViewModel.class);

        tvSummary = view.findViewById(R.id.tv_summary);
        emptyState = view.findViewById(R.id.empty_state);
        emptyTitle = view.findViewById(R.id.empty_title);
        emptyBody = view.findViewById(R.id.empty_body);
        recycler = view.findViewById(R.id.rv_customers);

        adapter = new CustomerAdapter(this::openCustomer);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);

        TextInputEditText search = view.findViewById(R.id.et_search);
        search.setText(viewModel.getQuery());
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                viewModel.setQuery(s.toString());
            }
        });

        MaterialSwitch archived = view.findViewById(R.id.switch_archived);
        archived.setChecked(viewModel.isIncludeArchived());
        archived.setOnCheckedChangeListener((b, checked) -> viewModel.setIncludeArchived(checked));

        ExtendedFloatingActionButton fab = view.findViewById(R.id.fab_add_customer);
        fab.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putLong(ARG_CUSTOMER_ID, 0L);
            NavHostFragment.findNavController(this).navigate(R.id.customerEditFragment, args);
        });
        // Shrink the button while scrolling down so it doesn't hide the last row.
        recycler.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if (dy > 0) fab.shrink(); else if (dy < 0) fab.extend();
            }
        });

        viewModel.getCustomers().observe(getViewLifecycleOwner(), this::render);
    }

    private void render(List<CustomerSummary> list) {
        adapter.submitList(list);
        boolean empty = list == null || list.isEmpty();
        emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        recycler.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) {
            if (viewModel.getQuery().isEmpty()) {
                emptyTitle.setText(R.string.empty_customers_title);
                emptyBody.setText(R.string.empty_customers_body);
                emptyBody.setVisibility(View.VISIBLE);
            } else {
                emptyTitle.setText(getString(R.string.empty_customers_search, viewModel.getQuery()));
                emptyBody.setVisibility(View.GONE);
            }
            tvSummary.setText("");
            return;
        }
        long outstanding = 0;
        for (CustomerSummary c : list) outstanding += c.outstandingPaise;
        tvSummary.setText(getString(R.string.customer_count, list.size(), MoneyUtils.format(outstanding)));
    }

    private void openCustomer(CustomerSummary c) {
        Bundle args = new Bundle();
        args.putLong(ARG_CUSTOMER_ID, c.id);
        NavHostFragment.findNavController(this).navigate(R.id.customerDetailFragment, args);
    }
}
