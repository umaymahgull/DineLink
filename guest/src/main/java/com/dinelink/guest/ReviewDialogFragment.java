package com.dinelink.guest;

import com.google.firebase.firestore.FirebaseFirestoreException;
import com.dinelink.core.data.BillRepository;
import com.dinelink.core.data.AuthRepository;
import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.Prefs;
import com.dinelink.guest.databinding.DialogReviewBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** 1-5 stars and an optional comment. Written once to reviews/{sessionId_uid}. */
public class ReviewDialogFragment extends DialogFragment {

    public static ReviewDialogFragment newInstance(String sessionId, int tableNumber) {
        ReviewDialogFragment f = new ReviewDialogFragment();
        Bundle a = new Bundle();
        a.putString("sid", sessionId);
        a.putInt("table", tableNumber);
        f.setArguments(a);
        return f;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        DialogReviewBinding b = DialogReviewBinding.inflate(LayoutInflater.from(requireContext()));
        String sid = requireArguments().getString("sid");
        int table = requireArguments().getInt("table");
        String uid = AuthRepository.uid();

        b.skipButton.setOnClickListener(v -> dismiss());
        b.submitButton.setOnClickListener(v -> {
            int rating = Math.round(b.ratingBar.getRating());
            if (rating < 1) {
                Ui.toast(getContext(), "Tap a star first.");
                return;
            }
            b.submitButton.setEnabled(false);
            String comment = Ui.text(b.commentInput);
            android.content.Context app = requireContext().getApplicationContext();
            BillRepository.submitReview(sid, uid, table, rating, comment)
                    .addOnSuccessListener(x -> {
                        Prefs.putBool(app, Prefs.REVIEWED_PREFIX + sid, true);
                        Ui.toast(app, "Thank you for your review!");
                        if (isAdded()) dismiss();
                    })
                    .addOnFailureListener(e -> {
                        // The rules allow one review per visit, and only after payment.
                        boolean refusedByRules = e instanceof FirebaseFirestoreException
                                && ((FirebaseFirestoreException) e).getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED;
                        if (refusedByRules) {
                            Prefs.putBool(app, Prefs.REVIEWED_PREFIX + sid, true);
                            Ui.toast(app, "This visit already has your review.");
                            if (isAdded()) dismiss();
                        } else {
                            b.submitButton.setEnabled(true);
                            Ui.toast(app, "Could not send the review. Check your internet.");
                        }
                    });
        });
        return new MaterialAlertDialogBuilder(requireContext()).setView(b.getRoot()).create();
    }
}
