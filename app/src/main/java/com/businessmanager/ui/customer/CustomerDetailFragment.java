package com.businessmanager.ui.customer;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.businessmanager.R;
import com.businessmanager.adapters.TransactionAdapter;
import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.model.CustomerSummary;
import com.businessmanager.data.model.HistoryItem;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.utils.Formatters;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.utils.PhoneUtils;
import com.businessmanager.viewmodel.CustomerDetailViewModel;
import com.businessmanager.viewmodel.CustomerDetailViewModel.Tab;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

/** Customer profile: contact actions, totals, and quotation / invoice / payment history. */
public class CustomerDetailFragment extends Fragment {

    private CustomerDetailViewModel viewModel;
    private Customer customer;
    /** Set once we delete, so the "customer disappeared" observer doesn't show an error. */
    private boolean deleting = false;
    /** Ensures we only leave the screen once even if LiveData emits null more than once. */
    private boolean closed = false;

    private TextView tvAvatar, tvName, tvCompany, tvArchived, tvContact, tvNotes, tvEmpty;
    private MaterialButton btnCall, btnWhatsApp;
    private View cardBusiness, cardReceived, cardOutstanding, cardLast;
    private TransactionAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_customer_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        long id = requireArguments().getLong(CustomerListFragment.ARG_CUSTOMER_ID);
        viewModel = new ViewModelProvider(this).get(CustomerDetailViewModel.class);
        viewModel.start(id);

        tvAvatar = view.findViewById(R.id.tv_avatar);
        tvName = view.findViewById(R.id.tv_name);
        tvCompany = view.findViewById(R.id.tv_company);
        tvArchived = view.findViewById(R.id.tv_archived);
        tvContact = view.findViewById(R.id.tv_contact);
        tvNotes = view.findViewById(R.id.tv_notes);
        tvEmpty = view.findViewById(R.id.tv_empty_transactions);
        btnCall = view.findViewById(R.id.btn_call);
        btnWhatsApp = view.findViewById(R.id.btn_whatsapp);
        cardBusiness = view.findViewById(R.id.card_business);
        cardReceived = view.findViewById(R.id.card_received);
        cardOutstanding = view.findViewById(R.id.card_outstanding);
        cardLast = view.findViewById(R.id.card_last);

        initCard(cardBusiness, R.string.stat_total_business, R.drawable.ic_revenue);
        initCard(cardReceived, R.string.stat_total_received, R.drawable.ic_received);
        initCard(cardOutstanding, R.string.stat_outstanding, R.drawable.ic_pending);
        initCard(cardLast, R.string.stat_last_transaction, R.drawable.ic_dashboard);

        btnCall.setOnClickListener(v -> call());
        btnWhatsApp.setOnClickListener(v -> openWhatsApp());
        view.findViewById(R.id.btn_edit).setOnClickListener(v -> openEdit());

        RecyclerView rv = view.findViewById(R.id.rv_transactions);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new TransactionAdapter(this::onTransactionClick);
        rv.setAdapter(adapter);

        ChipGroup tabs = view.findViewById(R.id.chip_group_tabs);
        tabs.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int c = ids.get(0);
            viewModel.setTab(c == R.id.chip_quotations ? Tab.QUOTATIONS
                    : c == R.id.chip_invoices ? Tab.INVOICES
                    : c == R.id.chip_payments ? Tab.PAYMENTS : Tab.HISTORY);
        });

        requireActivity().addMenuProvider(menuProvider, getViewLifecycleOwner(), Lifecycle.State.RESUMED);

        viewModel.getCustomer().observe(getViewLifecycleOwner(), this::renderCustomer);
        viewModel.getSummary().observe(getViewLifecycleOwner(), this::renderSummary);
        viewModel.getVisibleItems().observe(getViewLifecycleOwner(), this::renderItems);
        viewModel.getActionResult().observe(getViewLifecycleOwner(), e -> {
            CustomerDetailViewModel.ActionResult r = e.getIfNotHandled();
            if (r != null) onActionResult(r);
        });
    }

    // ---------------------------------------------------------------- rendering

    private void renderCustomer(@Nullable Customer c) {
        if (c == null) {
            if (closed) return;
            closed = true;
            if (!deleting) {
                Toast.makeText(requireContext(), R.string.customer_not_found, Toast.LENGTH_SHORT).show();
            }
            NavHostFragment.findNavController(this).navigateUp();
            return;
        }
        customer = c;
        ActionBar bar = ((AppCompatActivity) requireActivity()).getSupportActionBar();
        if (bar != null) bar.setTitle(c.name);
        tvAvatar.setText(PhoneUtils.initials(c.name));
        tvName.setText(c.name);
        tvCompany.setText(c.companyName);
        tvCompany.setVisibility(c.companyName == null ? View.GONE : View.VISIBLE);
        tvArchived.setVisibility(c.isArchived ? View.VISIBLE : View.GONE);

        StringBuilder contact = new StringBuilder();
        appendLine(contact, c.phone.isEmpty() ? null : "📞 " + c.phone);
        appendLine(contact, c.email == null ? null : "✉ " + c.email);
        appendLine(contact, c.address == null ? null : "📍 " + c.address);
        tvContact.setText(contact);
        tvContact.setVisibility(contact.length() == 0 ? View.GONE : View.VISIBLE);
        tvNotes.setText(c.notes);
        tvNotes.setVisibility(c.notes == null ? View.GONE : View.VISIBLE);

        boolean hasPhone = !c.phone.isEmpty();
        btnCall.setEnabled(hasPhone);
        btnWhatsApp.setEnabled(hasPhone && PhoneUtils.toWhatsAppNumber(c.phone) != null);
        requireActivity().invalidateOptionsMenu();
    }

    private void renderSummary(@Nullable CustomerSummary s) {
        if (s == null) return;
        setCard(cardBusiness, MoneyUtils.format(s.totalInvoicedPaise), R.color.bm_on_surface);
        setCard(cardReceived, MoneyUtils.format(s.totalReceivedPaise), R.color.bm_positive);
        setCard(cardOutstanding, MoneyUtils.format(s.outstandingPaise),
                s.outstandingPaise > 0 ? R.color.bm_negative : R.color.bm_on_surface);
        setCard(cardLast, s.lastTransactionDate == null ? getString(R.string.none_yet)
                : Formatters.date(s.lastTransactionDate), R.color.bm_on_surface);
    }

    private void renderItems(List<HistoryItem> items) {
        adapter.submitList(items);
        boolean empty = items == null || items.isEmpty();
        tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            Tab t = viewModel.getTab().getValue();
            tvEmpty.setText(t == Tab.QUOTATIONS ? R.string.empty_customer_quotations
                    : t == Tab.INVOICES ? R.string.empty_customer_invoices
                    : t == Tab.PAYMENTS ? R.string.empty_customer_payments : R.string.empty_history);
        }
    }

    private void initCard(View card, @StringRes int label, @DrawableRes int icon) {
        ((TextView) card.findViewById(R.id.stat_label)).setText(label);
        ((ImageView) card.findViewById(R.id.stat_icon)).setImageResource(icon);
    }

    private void setCard(View card, String value, int colorRes) {
        TextView v = card.findViewById(R.id.stat_value);
        v.setText(value);
        v.setTextColor(ContextCompat.getColor(requireContext(), colorRes));
    }

    private static void appendLine(StringBuilder sb, String line) {
        if (line == null) return;
        if (sb.length() > 0) sb.append('\n');
        sb.append(line);
    }

    // ---------------------------------------------------------------- actions

    private void call() {
        if (customer == null || customer.phone.isEmpty()) {
            Toast.makeText(requireContext(), R.string.no_phone, Toast.LENGTH_SHORT).show();
            return;
        }
        // ACTION_DIAL opens the dialer with the number filled in; the user presses call.
        start(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + customer.phone)));
    }

    private void openWhatsApp() {
        String link = customer == null ? null : PhoneUtils.whatsAppLink(customer.phone, null);
        if (link == null) {
            Toast.makeText(requireContext(), R.string.no_phone, Toast.LENGTH_SHORT).show();
            return;
        }
        // Opens the chat only. Nothing is sent without the user pressing send in WhatsApp.
        start(new Intent(Intent.ACTION_VIEW, Uri.parse(link)));
    }

    private void start(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(requireContext(), R.string.no_app_for_action, Toast.LENGTH_SHORT).show();
        }
    }

    private void openEdit() {
        Bundle args = new Bundle();
        args.putLong(CustomerListFragment.ARG_CUSTOMER_ID, viewModel.getCustomerId());
        NavHostFragment.findNavController(this).navigate(R.id.customerEditFragment, args);
    }

    private void onTransactionClick(HistoryItem item) {
        if (item.type == HistoryItem.Type.QUOTATION) {
            Bundle b = new Bundle();
            b.putLong("quotationId", item.id);
            NavHostFragment.findNavController(this).navigate(R.id.quotationDetailFragment, b);
            return;
        }
        Bundle b = new Bundle();
        if (item.type == HistoryItem.Type.INVOICE) {
            b.putLong("invoiceId", item.id);
            NavHostFragment.findNavController(this).navigate(R.id.invoiceDetailFragment, b);
        } else {
            b.putLong("paymentId", item.id);
            NavHostFragment.findNavController(this).navigate(R.id.paymentEditFragment, b);
        }
    }

    private void confirmArchive() {
        if (customer == null) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.archive_customer_title, customer.name))
                .setMessage(R.string.archive_customer_body)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_archive, (d, w) -> viewModel.setArchived(true))
                .show();
    }

    private void confirmDelete() {
        if (customer == null) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.delete_customer_title, customer.name))
                .setMessage(R.string.delete_customer_body)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_delete, (d, w) -> {
                    deleting = true;
                    viewModel.delete();
                })
                .show();
    }

    private void onActionResult(CustomerDetailViewModel.ActionResult r) {
        RepoResult<Boolean> res = r.result;
        if (r.action == CustomerDetailViewModel.Action.DELETE) {
            if (res.isOk()) {
                Toast.makeText(requireContext(), R.string.customer_deleted, Toast.LENGTH_SHORT).show();
                // renderCustomer(null) navigates back once the row disappears.
                return;
            }
            deleting = false;
            MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.cannot_delete_title)
                    .setMessage(res.message)
                    .setNegativeButton(android.R.string.ok, null);
            if (res.code == RepoResult.Code.CONFLICT && customer != null && !customer.isArchived) {
                b.setPositiveButton(R.string.archive_instead, (d, w) -> viewModel.setArchived(true));
            }
            b.show();
            return;
        }
        if (res.isOk()) {
            Toast.makeText(requireContext(), r.action == CustomerDetailViewModel.Action.ARCHIVE
                    ? R.string.customer_archived : R.string.customer_restored, Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(requireContext(), res.message, Toast.LENGTH_LONG).show();
        }
    }

    private final MenuProvider menuProvider = new MenuProvider() {
        @Override
        public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
            inflater.inflate(R.menu.menu_customer_detail, menu);
        }

        @Override
        public void onPrepareMenu(@NonNull Menu menu) {
            MenuItem archive = menu.findItem(R.id.action_archive_customer);
            if (archive != null && customer != null) {
                archive.setTitle(customer.isArchived ? R.string.action_restore : R.string.action_archive);
            }
        }

        @Override
        public boolean onMenuItemSelected(@NonNull MenuItem item) {
            int id = item.getItemId();
            if (id == R.id.action_new_quotation_for_customer) {
                Bundle b = new Bundle();
                b.putLong(CustomerListFragment.ARG_CUSTOMER_ID, viewModel.getCustomerId());
                NavHostFragment.findNavController(CustomerDetailFragment.this).navigate(R.id.quotationEditFragment, b);
                return true;
            } else if (id == R.id.action_edit_customer) {
                openEdit();
                return true;
            } else if (id == R.id.action_archive_customer) {
                if (customer != null && customer.isArchived) viewModel.setArchived(false);
                else confirmArchive();
                return true;
            } else if (id == R.id.action_delete_customer) {
                confirmDelete();
                return true;
            }
            return false;
        }
    };
}
