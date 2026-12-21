package com.dinelink.guest;

import com.dinelink.core.data.AuthRepository;
import android.content.Intent;
import android.os.Bundle;
import android.view.inputmethod.EditorInfo;

import androidx.appcompat.app.AppCompatActivity;

import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.Prefs;
import com.dinelink.guest.databinding.ActivityCustomerAuthBinding;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;

/**
 * Customer sign in and "Create account" (email + password, or Google). Used from the Welcome screen,
 * and from the Account tab by a guest who wants to sign in (EXTRA_UPGRADE keeps their table and history).
 */
public class CustomerAuthActivity extends AppCompatActivity {

    public static final String EXTRA_UPGRADE = "upgrade";
    public static final String EXTRA_CREATE = "create";

    private ActivityCustomerAuthBinding b;
    private boolean createMode;
    private boolean upgrade;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityCustomerAuthBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        Ui.applyInsets(this, R.color.pine_800, true);

        upgrade = getIntent().getBooleanExtra(EXTRA_UPGRADE, false);
        createMode = getIntent().getBooleanExtra(EXTRA_CREATE, false);

        b.backButton.setOnClickListener(v -> finish());
        b.modeToggle.check(createMode ? R.id.createTab : R.id.signInTab);
        b.modeToggle.addOnButtonCheckedListener((group, id, checked) -> {
            if (!checked) return;
            createMode = id == R.id.createTab;
            applyMode();
        });
        b.primaryButton.setOnClickListener(v -> submit());
        b.passwordInput.setOnEditorActionListener((v, action, e) -> {
            if (action == EditorInfo.IME_ACTION_GO) {
                submit();
                return true;
            }
            return false;
        });
        b.forgotButton.setOnClickListener(v -> resetPassword());
        b.googleButton.setOnClickListener(v -> googleSignIn());
        applyMode();
    }

    private void applyMode() {
        Ui.show(b.nameLayout, createMode);
        Ui.show(b.forgotButton, !createMode);
        Ui.show(b.perksText, createMode);
        b.title.setText(createMode ? "Join DineLink" : "Welcome back");
        b.subtitle.setText(createMode
                ? "Create a free customer account to keep your orders and favourites."
                : "Sign in to your DineLink customer account.");
        b.primaryButton.setText(createMode ? "Create account" : "Sign in");
        showError(null);
    }

    // ------------------------------ email ------------------------------

    private void submit() {
        Ui.hideKeyboard(b.getRoot());
        String name = Ui.text(b.nameInput).trim();
        String email = Ui.text(b.emailInput).trim();
        String password = Ui.text(b.passwordInput);
        b.nameLayout.setError(null);
        b.emailLayout.setError(null);
        b.passwordLayout.setError(null);
        showError(null);

        if (createMode && name.isEmpty()) {
            b.nameLayout.setError("Enter your name");
            return;
        }
        if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            b.emailLayout.setError("Enter a valid email");
            return;
        }
        if (password.length() < 6) {
            b.passwordLayout.setError("At least 6 characters");
            return;
        }

        setBusy(true);
        FirebaseUser current = AuthRepository.user();
        Task<?> task;
        boolean linking = false;
        if (createMode) {
            if (current != null && current.isAnonymous()) {
                // Keep the same uid, so the guest's table, orders and history carry over.
                linking = true;
                task = current.linkWithCredential(EmailAuthProvider.getCredential(email, password));
            } else {
                task = AuthRepository.auth().createUserWithEmailAndPassword(email, password);
            }
        } else {
            task = AuthRepository.signIn(email, password);
        }
        final boolean wasLinked = linking;
        task.addOnSuccessListener(r -> finishSignedIn(name, email, wasLinked))
                .addOnFailureListener(e -> {
                    setBusy(false);
                    showError(friendly(e));
                });
    }

    private void resetPassword() {
        String email = Ui.text(b.emailInput).trim();
        if (email.isEmpty()) {
            b.emailLayout.setError("Enter your email first");
            return;
        }
        AuthRepository.sendPasswordReset(email)
                .addOnSuccessListener(v -> Ui.toast(this, "Password reset email sent."))
                .addOnFailureListener(e -> showError(friendly(e)));
    }

    // ------------------------------ google ------------------------------

    private void googleSignIn() {
        showError(null);
        setBusy(true);
        FirebaseUser current = AuthRepository.user();
        if (current != null && !current.isAnonymous() && !upgrade) {
            AuthRepository.signOut();
        }
        AuthRepository.ensureSignedIn()
                .addOnSuccessListener(v -> GoogleSignInHelper.link(this, new GoogleSignInHelper.Callback() {
                    @Override
                    public void onLinked(String name, String email) {
                        finishSignedIn(name == null ? "" : name, email == null ? "" : email, true);
                    }

                    @Override
                    public void onCollision(AuthCredential credential) {
                        // That Google account is already a customer: just sign in to it.
                        AuthRepository.auth().signInWithCredential(credential)
                                .addOnSuccessListener(r -> {
                                    FirebaseUser u = r.getUser();
                                    finishSignedIn(u != null && u.getDisplayName() != null ? u.getDisplayName() : "",
                                            u != null && u.getEmail() != null ? u.getEmail() : "", false);
                                })
                                .addOnFailureListener(e -> {
                                    setBusy(false);
                                    showError(friendly(e));
                                });
                    }

                    @Override
                    public void onError(String message) {
                        setBusy(false);
                        showError(message);
                    }
                }))
                .addOnFailureListener(e -> {
                    setBusy(false);
                    showError(friendly(e));
                });
    }

    // ------------------------------ done ------------------------------

    private void finishSignedIn(String name, String email, boolean linked) {
        FirebaseUser u = AuthRepository.user();
        String finalName = !name.isEmpty() ? name
                : (u != null && u.getDisplayName() != null ? u.getDisplayName() : "Customer");
        String finalEmail = !email.isEmpty() ? email : (u != null && u.getEmail() != null ? u.getEmail() : "");
        AuthRepository.becomeCustomer(finalName, finalEmail)
                .addOnSuccessListener(ok -> {
                    if (!Boolean.TRUE.equals(ok)) {
                        AuthRepository.signOut();
                        setBusy(false);
                        showError("That is a staff account. Go back and choose Staff sign in.");
                        return;
                    }
                    Prefs.putString(this, Prefs.MODE, Prefs.MODE_CUSTOMER);
                    if (upgrade && linked) {
                        Ui.toast(this, "You are now signed in as a customer.");
                        finish();
                    } else {
                        Intent i = new Intent(this, EntryActivity.class);
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(i);
                        finish();
                    }
                })
                .addOnFailureListener(e -> {
                    setBusy(false);
                    showError("Signed in, but your profile could not be saved. Check your connection and try again.");
                });
    }

    private void setBusy(boolean busy) {
        Ui.show(b.progress, busy);
        b.primaryButton.setEnabled(!busy);
        b.googleButton.setEnabled(!busy);
    }

    private void showError(String msg) {
        b.errorText.setText(msg);
        Ui.show(b.errorText, msg != null && !msg.isEmpty());
    }

    private String friendly(Throwable e) {
        if (e instanceof FirebaseAuthWeakPasswordException) return "Choose a stronger password (6+ characters).";
        if (e instanceof FirebaseAuthUserCollisionException) {
            return "That email already has an account. Use Sign in instead.";
        }
        if (e instanceof FirebaseAuthInvalidUserException) return "No account found for that email.";
        if (e instanceof FirebaseAuthInvalidCredentialsException) return "Wrong email or password.";
        if (e instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) e).getErrorCode();
            if ("ERROR_NETWORK_REQUEST_FAILED".equals(code)) return "No internet connection.";
            if ("ERROR_TOO_MANY_REQUESTS".equals(code)) return "Too many attempts. Try again in a few minutes.";
        }
        String m = e.getMessage();
        if (m != null && m.toLowerCase().contains("network")) return "No internet connection.";
        return "Something went wrong. Please try again.";
    }
}
