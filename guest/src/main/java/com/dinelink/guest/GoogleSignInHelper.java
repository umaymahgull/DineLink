package com.dinelink.guest;

import com.dinelink.core.data.UserRepository;
import com.dinelink.core.data.AuthRepository;
import android.app.Activity;
import android.os.CancellationSignal;

import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.NoCredentialException;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Optional Google account for guests (Section 7.2). Links Google to the current anonymous
 * account, so the uid (and the table, orders and history) stay the same.
 */
public final class GoogleSignInHelper {

    private static final Logger LOG = Logger.getLogger(GoogleSignInHelper.class.getName());
    private GoogleSignInHelper() { }

    public interface Callback {
        void onLinked(String name, String email);
        /** That Google account already belongs to another guest profile. */
        void onCollision(AuthCredential credentialToSwitchTo);
        void onError(String message);
    }

    public static boolean isConfigured() {
        return !BuildConfig.WEB_CLIENT_ID.startsWith("WEB_OAUTH");
    }

    public static void link(Activity activity, Callback cb) {
        if (!isConfigured()) {
            cb.onError("Google sign-in is not set up yet: put your Web client ID in guest/build.gradle (WEB_CLIENT_ID).");
            return;
        }
        // "Sign in with Google" button flow: always shows Google's account chooser
        // (and lets the user add an account), unlike the silent GetGoogleIdOption bottom sheet,
        // which often answers "no credentials" on emulators and fresh phones.
        GetSignInWithGoogleOption option = new GetSignInWithGoogleOption.Builder(BuildConfig.WEB_CLIENT_ID)
                .build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build();

        CredentialManager.create(activity).getCredentialAsync(activity, request, new CancellationSignal(),
                ContextCompat.getMainExecutor(activity),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse result) {
                        Credential c = result.getCredential();
                        if (c instanceof CustomCredential
                                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(c.getType())) {
                            GoogleIdTokenCredential g = GoogleIdTokenCredential.createFrom(c.getData());
                            linkToken(g.getIdToken(), cb);
                        } else {
                            cb.onError("That account type is not supported.");
                        }
                    }

                    @Override
                    public void onError(GetCredentialException e) {
                        LOG.log(Level.WARNING, "Google sign-in failed", e); // the exception names the failure type
                        cb.onError(explain(e));
                    }
                });
    }

    /** Turns the Credential Manager error into a message that says what to fix. */
    private static String explain(GetCredentialException e) {
        if (e instanceof GetCredentialCancellationException) {
            return "Google sign-in was cancelled.";
        }
        if (e instanceof NoCredentialException) {
            return "No Google account found. Add a Google account in the phone's Settings "
                    + "(on an emulator use a system image \"with Google Play\").";
        }
        String message = e.getMessage() == null ? "" : e.getMessage();
        if (message.contains("28444") || message.toLowerCase().contains("developer console")) {
            return "Google sign-in is not set up for this app yet: add the debug SHA-1 in Firebase "
                    + "and download google-services.json again.";
        }
        return "Google sign-in failed: " + (message.isEmpty() ? e.getClass().getSimpleName() : message);
    }

    private static void linkToken(String idToken, Callback cb) {
        FirebaseUser user = AuthRepository.user();
        if (user == null) {
            cb.onError("Not signed in.");
            return;
        }
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        user.linkWithCredential(credential)
                .addOnSuccessListener(result -> {
                    FirebaseUser u = result.getUser();
                    String name = u != null ? u.getDisplayName() : null;
                    String email = u != null ? u.getEmail() : null;
                    Map<String, Object> m = new HashMap<>();
                    if (name != null) m.put("displayName", name);
                    if (email != null) m.put("email", email);
                    UserRepository.update(user.getUid(), m);
                    cb.onLinked(name, email);
                })
                .addOnFailureListener(e -> {
                    if (e instanceof FirebaseAuthUserCollisionException
                            && ((FirebaseAuthUserCollisionException) e).getUpdatedCredential() != null) {
                        cb.onCollision(((FirebaseAuthUserCollisionException) e).getUpdatedCredential());
                    } else {
                        LOG.log(Level.WARNING, "Linking Google failed", e);
                        cb.onError("Could not link the Google account: " + e.getMessage());
                    }
                });
    }
}
