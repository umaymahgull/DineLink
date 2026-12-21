package com.dinelink.staff;

import com.dinelink.core.data.AuthRepository;
import android.os.Bundle;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.dinelink.core.ui.Ui;
import com.dinelink.staff.databinding.FragmentAuthBinding;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.FirebaseNetworkException;

/** Staff sign in, "Create staff account" and "Reset password", all in one screen. */
public class AuthFragment extends Fragment {

    private static final int LOGIN = 0;
    private static final int REGISTER = 1;
    private static final int RESET = 2;

    private FragmentAuthBinding b;
    private int mode = LOGIN;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentAuthBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        b.forgotButton.setOnClickListener(v -> setMode(RESET));
        b.createButton.setOnClickListener(v -> setMode(REGISTER));
        b.backButton.setOnClickListener(v -> setMode(LOGIN));
        b.primaryButton.setOnClickListener(v -> submit());
        setMode(LOGIN);
    }

    private void setMode(int m) {
        mode = m;
        Ui.show(b.errorText, false);
        Ui.show(b.nameLayout, m == REGISTER);
        Ui.show(b.passwordLayout, m != RESET);
        Ui.show(b.loginLinks, m == LOGIN);
        Ui.show(b.backButton, m != LOGIN);
        b.passwordLayout.setHelperText(m == REGISTER ? "At least 8 characters." : null);
        if (m == LOGIN) {
            b.title.setText("Welcome back");
            b.subtitle.setText("Sign in with your staff email.");
            b.primaryButton.setText("Sign in");
        } else if (m == REGISTER) {
            b.title.setText("Create staff account");
            b.subtitle.setText("The owner approves your role before you can work.");
            b.primaryButton.setText("Create account");
        } else {
            b.title.setText("Reset password");
            b.subtitle.setText("We will email you a link to choose a new one.");
            b.primaryButton.setText("Send reset link");
        }
    }

    private void submit() {
        String name = Ui.text(b.nameInput);
        String email = Ui.text(b.emailInput);
        String password = b.passwordInput.getText() == null ? "" : b.passwordInput.getText().toString();

        // Simple checks before we call Firebase
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showError("Enter a valid email address.");
            return;
        }
        if (mode == REGISTER && name.length() < 2) {
            showError("Enter your full name.");
            return;
        }
        if (mode == REGISTER && password.length() < 8) {
            showError("The password needs at least 8 characters.");
            return;
        }
        if (mode == LOGIN && password.isEmpty()) {
            showError("Enter your password.");
            return;
        }

        setBusy(true);
        Task<?> task;
        if (mode == LOGIN) task = AuthRepository.signIn(email, password);
        else if (mode == REGISTER) task = AuthRepository.register(name, email, password);
        else task = AuthRepository.sendPasswordReset(email);

        task.addOnCompleteListener(t -> {
            if (b == null) return;
            setBusy(false);
            if (!t.isSuccessful()) {
                showError(friendlyError(t.getException()));
                return;
            }
            if (mode == RESET) {
                Ui.toast(getContext(), "Check your inbox for the reset link.");
                setMode(LOGIN);
            } else {
                ((StaffLaunchActivity) requireActivity()).route();
            }
        });
    }

    private static String friendlyError(Exception e) {
        if (e instanceof FirebaseNetworkException) return "No internet connection. Try again.";
        if (e instanceof FirebaseAuthWeakPasswordException) return "Choose a stronger password.";
        if (e instanceof FirebaseAuthUserCollisionException) return "An account with this email already exists. Sign in instead.";
        if (e instanceof FirebaseAuthInvalidUserException) return "No staff account uses this email.";
        if (e instanceof FirebaseAuthInvalidCredentialsException) return "Email or password is not right.";
        return "Something went wrong. Please try again.";
    }

    private void showError(String msg) {
        b.errorText.setText(msg);
        Ui.show(b.errorText, true);
    }

    private void setBusy(boolean busy) {
        Ui.show(b.progress, busy);
        b.primaryButton.setEnabled(!busy);
        if (busy) Ui.show(b.errorText, false);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
