package com.dinelink.guest;

import com.dinelink.core.data.TableRepository;
import com.dinelink.core.data.AuthRepository;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;

import androidx.appcompat.app.AppCompatActivity;

import com.dinelink.core.model.DiningTable;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.Prefs;
import com.dinelink.guest.databinding.ActivityEntryBinding;
import com.dinelink.staff.StaffLaunchActivity;
import com.google.firebase.auth.FirebaseUser;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanner;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;

import java.util.List;
import java.util.Locale;

/**
 * Finds the table (Section 14.3). Opened from the welcome screen or by a table link. It signs the guest in anonymously and then
 * finds the table in this order:
 *   1. the link that opened the app (https://YOUR_PROJECT.web.app/t/T04)
 *   2. the Play Store install referrer (first launch only)
 *   3. the last table used on this phone
 *   4. otherwise "Find your table": scan the QR code or type the number.
 */
public class EntryActivity extends AppCompatActivity {

    private ActivityEntryBinding b;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // A signed-in staff member who opens a table link goes to the staff screens, not the guest menu.
        FirebaseUser current = AuthRepository.user();
        if (Prefs.MODE_STAFF.equals(Prefs.getString(this, Prefs.MODE)) && current != null && !current.isAnonymous()) {
            startActivity(new Intent(this, StaffLaunchActivity.class));
            finish();
            return;
        }
        b = ActivityEntryBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        Ui.applyInsets(this, R.color.pine_800, true);

        b.retryButton.setOnClickListener(v -> signIn());
        b.scanButton.setOnClickListener(v -> scanQr());
        b.switchButton.setOnClickListener(v -> backToWelcome());
        b.backButton.setOnClickListener(v -> backToWelcome());
        // The phone's back button also returns to the welcome screen (instead of closing the app)
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                backToWelcome();
            }
        });
        b.continueButton.setOnClickListener(v -> manualEntry());
        b.tableNumberInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO) { manualEntry(); return true; }
            return false;
        });

        boolean wantsManual = getIntent().getBooleanExtra(EXTRA_FIND_TABLE, false);
        if (wantsManual) {
            showFind(null);
        }
        signIn();
    }

    /** Pass true to skip straight to "Find your table" (used by the Join screen's back button). */
    public static final String EXTRA_FIND_TABLE = "findTable";

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String fromLink = tableFromLink(intent);
        if (fromLink != null && AuthRepository.uid() != null) openTable(fromLink);
    }

    private void signIn() {
        b.retryButton.setVisibility(View.GONE);
        b.progress.setVisibility(View.VISIBLE);
        boolean member = Prefs.MODE_CUSTOMER.equals(Prefs.getString(this, Prefs.MODE));
        b.statusText.setText(member ? "Welcome back. Getting things ready."
                : "Signing you in as a guest. No account needed.");
        AuthRepository.ensureSignedIn()
                .addOnSuccessListener(v -> { rememberMode(); resolveTable(); })
                .addOnFailureListener(e -> {
                    b.progress.setVisibility(View.INVISIBLE);
                    b.statusText.setText("Could not sign in. Check your internet connection. "
                            + "(If this is a new project: is Anonymous sign-in enabled in Firebase?)");
                    b.retryButton.setVisibility(View.VISIBLE);
                });
    }

    /** Remembers which door this phone uses, so the welcome screen can be skipped next time. */
    private void rememberMode() {
        FirebaseUser u = AuthRepository.user();
        if (u != null && u.isAnonymous()) Prefs.putString(this, Prefs.MODE, Prefs.MODE_GUEST);
        else if (u != null && Prefs.getString(this, Prefs.MODE) == null) Prefs.putString(this, Prefs.MODE, Prefs.MODE_CUSTOMER);
    }

    /** "Not you? Switch" - forget the remembered choice and show the welcome screen again. */
    private void backToWelcome() {
        Prefs.putString(this, Prefs.MODE, null);
        Intent i = new Intent(this, WelcomeActivity.class);
        i.putExtra(WelcomeActivity.EXTRA_FORCE, true);
        startActivity(i);
        finish();
    }

    /** Steps 1 to 4 above. */
    private void resolveTable() {
        if (getIntent().getBooleanExtra(EXTRA_FIND_TABLE, false)) {
            showFind(null);
            return;
        }
        String fromLink = tableFromLink(getIntent());
        if (fromLink != null) {
            openTable(fromLink);
            return;
        }
        if (!Prefs.getBool(this, Prefs.REFERRER_HANDLED)) {
            ReferrerHelper.read(this, tableId -> runOnUiThread(() -> {
                Prefs.putBool(this, Prefs.REFERRER_HANDLED, true);
                if (tableId != null) openTable(tableId);
                else resolveSaved();
            }));
            return;
        }
        resolveSaved();
    }

    private void resolveSaved() {
        String saved = Prefs.getString(this, Prefs.LAST_TABLE_ID);
        if (saved != null) openTable(saved);
        else showFind(null);
    }

    /** "https://host/t/T04" -> "T04" */
    static String tableFromLink(Intent intent) {
        Uri data = intent == null ? null : intent.getData();
        if (data == null) return null;
        List<String> parts = data.getPathSegments();
        if (parts.size() >= 2 && "t".equals(parts.get(0))) return parts.get(1).toUpperCase(Locale.US);
        return null;
    }

    /** Checks the table exists, then opens the main guest screen. */
    private void openTable(String tableId) {
        b.loadingPanel.setVisibility(View.VISIBLE);
        b.findPanel.setVisibility(View.GONE);
        Ui.applyInsets(this, R.color.pine_800, true);
        b.progress.setVisibility(View.VISIBLE);
        b.openingTitle.setText("Opening " + prettyName(tableId));
        b.statusText.setText("Getting your table ready...");
        TableRepository.getTable(tableId)
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        Intent i = new Intent(this, GuestMainActivity.class);
                        i.putExtra(GuestMainActivity.EXTRA_TABLE_ID, tableId);
                        startActivity(i);
                        finish();
                    } else {
                        showFind("There is no " + prettyName(tableId).toLowerCase(Locale.US) + " here.");
                    }
                })
                .addOnFailureListener(e -> showFind("Could not reach the restaurant. Check your internet and try again."));
    }

    private static String prettyName(String tableId) {
        String digits = tableId.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return "Table " + tableId;
        return "Table " + Integer.parseInt(digits);
    }

    private void showFind(String error) {
        b.loadingPanel.setVisibility(View.GONE);
        b.findPanel.setVisibility(View.VISIBLE);
        Ui.applyInsets(this, R.color.page, Ui.isNight(this));
        b.tableNumberLayout.setError(error);
    }

    private void manualEntry() {
        int number = Ui.parseInt(b.tableNumberInput.getText(), -1);
        if (number <= 0) {
            b.tableNumberLayout.setError("Enter the number printed on your table.");
            return;
        }
        Ui.hideKeyboard(b.tableNumberInput);
        b.tableNumberLayout.setError(null);
        if (AuthRepository.uid() == null) { signIn(); return; }
        openTable(DiningTable.idForNumber(number));
    }

    /** Google Play services code scanner: no camera permission needed in our app. */
    private void scanQr() {
        GmsBarcodeScanner scanner = GmsBarcodeScanning.getClient(this);
        scanner.startScan()
                .addOnSuccessListener(barcode -> {
                    String raw = barcode.getRawValue();
                    String tableId = parseScanned(raw);
                    if (tableId == null) {
                        b.tableNumberLayout.setError("That QR code is not a DineLink table code.");
                    } else if (AuthRepository.uid() == null) {
                        signIn();
                    } else {
                        openTable(tableId);
                    }
                })
                .addOnFailureListener(e -> Ui.toast(this, "The scanner is not available. Type the table number instead."));
    }

    /** Accepts "https://.../t/T04", "T04" or "4". */
    static String parseScanned(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        int idx = s.indexOf("/t/");
        if (idx >= 0) {
            String rest = s.substring(idx + 3);
            int end = rest.indexOf('/');
            if (end >= 0) rest = rest.substring(0, end);
            int q = rest.indexOf('?');
            if (q >= 0) rest = rest.substring(0, q);
            return rest.isEmpty() ? null : rest.toUpperCase(Locale.US);
        }
        if (s.matches("(?i)T\\d{1,3}")) return DiningTable.idForNumber(Integer.parseInt(s.substring(1)));
        if (s.matches("\\d{1,3}")) return DiningTable.idForNumber(Integer.parseInt(s));
        return null;
    }
}
