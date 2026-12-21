package com.dinelink.staff;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.dinelink.staff.databinding.FragmentPendingBinding;

/** "Waiting for the owner". StaffLaunchActivity moves on by itself when the role changes. */
public class PendingFragment extends Fragment {

    public static PendingFragment newInstance(String email) {
        PendingFragment f = new PendingFragment();
        Bundle args = new Bundle();
        args.putString("email", email);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        FragmentPendingBinding b = FragmentPendingBinding.inflate(inflater, container, false);
        String email = getArguments() == null ? "" : getArguments().getString("email", "");
        b.messageText.setText("Your account " + email + " is ready. This screen moves on by itself once the owner assigns your role.");
        b.signOutButton.setOnClickListener(v -> ((StaffLaunchActivity) requireActivity()).signOut());
        return b.getRoot();
    }
}
