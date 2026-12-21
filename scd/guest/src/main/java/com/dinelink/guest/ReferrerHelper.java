package com.dinelink.guest;

import android.content.Context;
import android.net.Uri;

import com.android.installreferrer.api.InstallReferrerClient;
import com.android.installreferrer.api.InstallReferrerStateListener;
import com.android.installreferrer.api.ReferrerDetails;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Reads the Google Play install referrer once, right after installing from the Play Store
 * link on the table page: "...&referrer=table%3DT04" gives "T04" (Section 14.3, step 2).
 */
public final class ReferrerHelper {
    private static final Logger LOG = Logger.getLogger(ReferrerHelper.class.getName());

    private ReferrerHelper() { }

    public interface Callback {
        void onTable(String tableIdOrNull);
    }

    public static void read(Context context, Callback cb) {
        InstallReferrerClient client;
        try {
            client = InstallReferrerClient.newBuilder(context.getApplicationContext()).build();
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Install referrer client is not available", e);
            cb.onTable(null);
            return;
        }
        final InstallReferrerClient c = client;
        final boolean[] answered = {false};
        try {
            c.startConnection(new InstallReferrerStateListener() {
                @Override
                public void onInstallReferrerSetupFinished(int responseCode) {
                    String table = null;
                    if (responseCode == InstallReferrerClient.InstallReferrerResponse.OK) {
                        try {
                            ReferrerDetails details = c.getInstallReferrer();
                            table = parseTable(details.getInstallReferrer());
                        } catch (Exception e) {
                            // no referrer available: the guest picks the table by hand instead
                            LOG.log(Level.INFO, "No install referrer", e);
                        }
                    }
                    c.endConnection();
                    if (!answered[0]) {
                        answered[0] = true;
                        cb.onTable(table);
                    }
                }

                @Override
                public void onInstallReferrerServiceDisconnected() {
                    if (!answered[0]) {
                        answered[0] = true;
                        cb.onTable(null);
                    }
                }
            });
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Could not connect to the install referrer service", e);
            if (!answered[0]) {
                answered[0] = true;
                cb.onTable(null);
            }
        }
    }

    /** "table=T04&utm_source=..." -> "T04" */
    static String parseTable(String referrer) {
        if (referrer == null) return null;
        Uri uri = Uri.parse("https://x/?" + referrer);
        String t = uri.getQueryParameter("table");
        return t == null || t.trim().isEmpty() ? null : t.trim().toUpperCase(java.util.Locale.US);
    }
}
