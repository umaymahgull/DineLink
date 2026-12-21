package com.dinelink.staff;

import android.view.View;

import com.dinelink.core.ui.Ui;
import com.dinelink.staff.databinding.FragmentOwnerListBinding;

/**
 * Sets up the header of the owner list pages (title, back arrow, buttons, hint), which share the
 * layout fragment_owner_list.xml. Five pages did these same lines by hand before.
 */
final class OwnerListHeader {

    private OwnerListHeader() { }

    /** Shows the back arrow; it returns to the previous owner page. */
    static void back(FragmentOwnerListBinding b, OwnerActivity host) {
        Ui.show(b.backButton, true);
        b.backButton.setOnClickListener(v -> host.back());
    }

    /** Shows the main (gold) button. */
    static void primary(FragmentOwnerListBinding b, String text, View.OnClickListener onClick) {
        Ui.show(b.primaryButton, true);
        b.primaryButton.setText(text);
        b.primaryButton.setOnClickListener(onClick);
    }

    /** Shows the second button. */
    static void secondary(FragmentOwnerListBinding b, String text, View.OnClickListener onClick) {
        Ui.show(b.secondaryButton, true);
        b.secondaryButton.setText(text);
        b.secondaryButton.setOnClickListener(onClick);
    }

    /** Shows the grey help line under the header. */
    static void hint(FragmentOwnerListBinding b, String text) {
        Ui.show(b.hint, true);
        b.hint.setText(text);
    }
}
