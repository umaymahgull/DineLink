package com.dinelink.core.util;

import com.google.firebase.Timestamp;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Turns Firestore timestamps into short text for the screens.
 * Each method has a "millis" version so it can be unit-tested without Firebase.
 */
public final class TimeFmt {
    private TimeFmt() { }

    public static long now() {
        return System.currentTimeMillis();
    }

    private static long millis(Timestamp t) {
        return t == null ? now() : t.toDate().getTime();
    }

    /** "Just now", "5 min ago", "2 h ago", "3 d ago" */
    public static String relative(Timestamp t) {
        return relativeMillis(millis(t), now());
    }

    public static String relativeMillis(long then, long now) {
        long min = Math.max(0, (now - then) / 60000);
        if (min < 1) return "Just now";
        if (min < 60) return min + " min ago";
        long h = min / 60;
        if (h < 24) return h + " h ago";
        return (h / 24) + " d ago";
    }

    /** Timer for kitchen tickets and waiter calls: "04:12" (minutes can go past 59, e.g. "72:05"). */
    public static String countUp(Timestamp since) {
        return countUpMillis(millis(since), now());
    }

    public static String countUpMillis(long since, long now) {
        long s = Math.max(0, (now - since) / 1000);
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
    }

    /** "~6 min", or "Any moment now" once the estimate has passed. Never negative. */
    public static String etaMinutes(Timestamp estimatedReadyAt) {
        if (estimatedReadyAt == null) return "";
        return etaMillis(estimatedReadyAt.toDate().getTime(), now());
    }

    public static String etaMillis(long readyAt, long now) {
        long min = (readyAt - now) / 60000; // floored
        if (min <= 0) return "Any moment now";
        return "~" + min + " min";
    }

    /** How long something has been open: "41 min" or "1 h 12 m". */
    public static String duration(Timestamp since) {
        return durationMillis(millis(since), now());
    }

    public static String durationMillis(long since, long now) {
        long min = Math.max(0, (now - since) / 60000);
        if (min < 60) return min + " min";
        return (min / 60) + " h " + (min % 60) + " m";
    }

    public static long minutesSince(Timestamp t) {
        return Math.max(0, (now() - millis(t)) / 60000);
    }

    /** "7:42 pm" */
    public static String clock(Timestamp t) {
        return clock(t == null ? new Date() : t.toDate());
    }

    public static String clock(Date d) {
        return new SimpleDateFormat("h:mm a", Locale.US).format(d).toLowerCase(Locale.US);
    }

    /** "2 Dec 2026" */
    public static String date(Timestamp t) {
        Date d = t == null ? new Date() : t.toDate();
        return new SimpleDateFormat("d MMM yyyy", Locale.US).format(d);
    }
}
