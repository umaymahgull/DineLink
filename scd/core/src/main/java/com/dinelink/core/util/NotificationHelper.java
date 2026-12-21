package com.dinelink.core.util;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.dinelink.core.R;

/**
 * Local notifications only (Section 13). They are fired from Firestore listeners while
 * the app is running. There is no server push, so nothing arrives once the app is swiped away.
 */
public final class NotificationHelper {
    private NotificationHelper() { }

    public static final String CHANNEL_ID = "order_updates";
    private static int nextId = 100;

    /** Called once from DineLinkApp.onCreate(). */
    public static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                    context.getString(R.string.notif_channel_name), NotificationManager.IMPORTANCE_HIGH);
            NotificationManager nm = context.getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }
    }

    public static void orderReady(Context context, String ticket, int tableNumber) {
        show(context, R.drawable.ic_restaurant, "Order " + ticket + " is ready",
                "Your food for Table " + tableNumber + " is on its way.");
    }

    public static void callAcknowledged(Context context, String type) {
        show(context, R.drawable.ic_call_waiter, "Your waiter is on the way", "We got your " + type + " request.");
    }

    /** Staff side: a new waiter call. */
    public static void newCall(Context context, int tableNumber, String type) {
        show(context, R.drawable.ic_call_waiter, "Table " + tableNumber + " is calling the waiter", "Request: " + type);
    }

    /** Staff side: the kitchen marked a ticket ready, so the waiter can serve it. */
    public static void readyToServe(Context context, String ticket, int tableNumber) {
        show(context, R.drawable.ic_restaurant, "Table " + tableNumber + ": food is ready to serve (ticket " + ticket + ")",
                "Pick it up from the kitchen, take it to the table and tap Mark served.");
    }

    /** Shows one notification. iconRes is the small icon in the status bar. */
    private static void show(Context context, int iconRes, String title, String text) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return; // the user said no to notifications; the in-app screens still update
        }
        NotificationCompat.Builder b = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(iconRes)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH);
        NotificationManagerCompat.from(context).notify(nextId++, b.build());
    }
}
