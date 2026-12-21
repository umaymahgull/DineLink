package com.dinelink.core.data;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * ADAPTER pattern: turns our simple {@link DataCallback} into the {@link EventListener} that
 * Firestore expects from {@code addSnapshotListener(...)}.
 *
 * <p>Firestore's listener gives a snapshot <i>and</i> an error, and the snapshot still has to be
 * converted to model objects, sorted and checked for "document missing". Before this class every
 * repository repeated those 8-12 lines (19 copies). Now a repository writes one line, e.g.</p>
 * <pre>
 *   query.addSnapshotListener(FirestoreListeners.list(Order.class, "orders", callback));
 * </pre>
 * and every read error is logged in the same way with {@code java.util.logging}.
 */
final class FirestoreListeners {

    private static final Logger LOG = Logger.getLogger(FirestoreListeners.class.getName());

    private FirestoreListeners() { }

    /** Every failed read is logged the same way, at WARNING level. */
    private static void logReadError(String what, Exception error) {
        if (LOG.isLoggable(Level.WARNING)) LOG.log(Level.WARNING, "Could not read " + what, error);
    }

    /**
     * Listener for a query: converts every document to {@code type}.
     * On a read error the problem is logged and the callback is not called.
     */
    static <T> EventListener<QuerySnapshot> list(Class<T> type, String what, DataCallback<List<T>> callback) {
        return list(type, what, null, null, callback);
    }

    /**
     * Listener for a query whose results are sorted on the phone.
     *
     * @param order   how to sort the list (null keeps Firestore's order)
     * @param onError value to send when reading fails, or null to send nothing
     */
    static <T> EventListener<QuerySnapshot> list(Class<T> type, String what, Comparator<T> order,
                                                 Supplier<List<T>> onError, DataCallback<List<T>> callback) {
        return query(what, snapshot -> {
            List<T> items = snapshot.toObjects(type);
            if (order != null) items.sort(order);
            return items;
        }, onError, callback);
    }

    /**
     * Listener for a query with a custom conversion (e.g. to a Set or a Map).
     *
     * @param convert turns the snapshot into the value the screen needs
     * @param onError value to send when reading fails, or null to send nothing
     */
    static <R> EventListener<QuerySnapshot> query(String what, Function<QuerySnapshot, R> convert,
                                                  Supplier<R> onError, DataCallback<R> callback) {
        return (snapshot, error) -> {
            if (error != null || snapshot == null) {
                logReadError(what, error);
                if (onError != null) callback.onData(onError.get());
                return;
            }
            callback.onData(convert.apply(snapshot));
        };
    }

    /**
     * Listener for one document. A missing document is sent as null; a read error is logged and
     * nothing is sent.
     */
    static <T> EventListener<DocumentSnapshot> document(Class<T> type, String what, DataCallback<T> callback) {
        return document(type, what, () -> null, null, callback);
    }

    /**
     * Listener for one document with explicit fall-backs.
     *
     * @param whenMissing value to send when the document does not exist (may supply null)
     * @param onError     value to send when reading fails, or null to send nothing
     */
    static <T> EventListener<DocumentSnapshot> document(Class<T> type, String what, Supplier<T> whenMissing,
                                                        Supplier<T> onError, DataCallback<T> callback) {
        return (snapshot, error) -> {
            if (error != null) {
                logReadError(what, error);
                if (onError != null) callback.onData(onError.get());
                return;
            }
            T value = snapshot != null && snapshot.exists() ? snapshot.toObject(type) : null;
            callback.onData(value != null ? value : whenMissing.get());
        };
    }
}
