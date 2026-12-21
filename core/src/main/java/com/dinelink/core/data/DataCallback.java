package com.dinelink.core.data;

/**
 * A simple "here is your data" callback.
 *
 * Firestore listeners are asynchronous: the data arrives a little later, and arrives AGAIN
 * every time it changes in the database. The repositories call onData(...) each time.
 *
 * Example:
 *   MenuRepository.observeMenuItems(items -> showOnScreen(items));
 */
public interface DataCallback<T> {
    void onData(T data);
}
