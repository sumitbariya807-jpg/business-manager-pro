package com.businessmanager.ui.common;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.DrawableRes;
import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.navigation.Navigation;

import com.businessmanager.R;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

/**
 * Bottom sheet opened by the "+" floating action button.
 * Built actions open their screen; the others name the phase in which they are built.
 */
public class QuickActionsBottomSheet extends BottomSheetDialogFragment {

    public static final String TAG = "QuickActionsBottomSheet";

    private static final class Action {
        final int label;
        final int icon;
        /** Navigation destination, or 0 if not built yet. */
        final int destination;
        final int phase;

        Action(@StringRes int label, @DrawableRes int icon, @IdRes int destination, int phase) {
            this.label = label;
            this.icon = icon;
            this.destination = destination;
            this.phase = phase;
        }
    }

    private static final Action[] ACTIONS = {
            new Action(R.string.qa_create_quotation, R.drawable.ic_quotation, R.id.quotationEditFragment, 4),
            new Action(R.string.qa_create_invoice, R.drawable.ic_invoice, R.id.invoiceEditFragment, 5),
            new Action(R.string.qa_add_payment, R.drawable.ic_payment, R.id.paymentEditFragment, 6),
            new Action(R.string.qa_add_expense, R.drawable.ic_expense, R.id.expenseEditFragment, 8),
            new Action(R.string.qa_add_purchase, R.drawable.ic_purchase, R.id.purchaseEditFragment, 8),
            new Action(R.string.qa_add_customer, R.drawable.ic_customer, R.id.customerEditFragment, 3),
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.bottom_sheet_quick_actions, container, false);
        LinearLayout list = root.findViewById(R.id.quick_action_container);
        for (Action action : ACTIONS) {
            View row = inflater.inflate(R.layout.item_quick_action, list, false);
            ((ImageView) row.findViewById(R.id.qa_icon)).setImageResource(action.icon);
            ((TextView) row.findViewById(R.id.qa_label)).setText(action.label);
            row.setOnClickListener(v -> onActionClicked(action));
            list.addView(row);
        }
        return root;
    }

    private void onActionClicked(Action action) {
        if (action.destination != 0) {
            Bundle args = new Bundle(); // all destinations default to "create new"
            Navigation.findNavController(requireActivity(), R.id.nav_host_fragment)
                    .navigate(action.destination, args);
        } else {
            Toast.makeText(requireContext(),
                    getString(R.string.qa_coming_in_phase, getString(action.label), action.phase),
                    Toast.LENGTH_SHORT).show();
        }
        dismiss();
    }
}
