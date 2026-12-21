package com.dinelink.core.cart;

import com.dinelink.core.exception.CartStorageException;
import com.dinelink.core.model.CartLine;

import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * CONCURRENT FEATURE: background autosave of the cart.
 *
 * <p>It is a {@link CartListener}. When the cart changes on the main (UI) thread, the new snapshot
 * is handed to one background worker thread, which writes the file. The UI thread never waits for
 * the disk, so tapping +/- quickly stays smooth.</p>
 *
 * <p><b>How races are avoided:</b></p>
 * <ul>
 *   <li>Only ONE worker thread ({@code newSingleThreadExecutor}) ever touches the file, so two
 *       writes can never interleave and corrupt it.</li>
 *   <li>The newest snapshot is kept in an {@link AtomicReference}. {@code getAndSet(null)} lets the
 *       worker take it atomically, so a quick burst of changes is written once (the latest wins)
 *       and an older cart can never overwrite a newer one.</li>
 *   <li>Snapshots are deep, read-only copies made inside the cart's lock, so the worker never reads
 *       a line while the UI thread is changing it.</li>
 * </ul>
 */
public class CartAutoSaver implements CartListener {

    private static final Logger LOG = Logger.getLogger(CartAutoSaver.class.getName());
    private static final long SHUTDOWN_WAIT_SECONDS = 2;

    private final CartStore store;
    private final ExecutorService worker;
    private final AtomicReference<List<CartLine>> pending = new AtomicReference<>();
    private final AtomicInteger writes = new AtomicInteger();

    /** @param store where to save the cart */
    public CartAutoSaver(CartStore store) {
        this.store = store;
        this.worker = Executors.newSingleThreadExecutor(runnable -> {
            Thread t = new Thread(runnable, "cart-autosave");
            t.setDaemon(true);
            return t;
        });
    }

    @Override
    public void onCartChanged(List<CartLine> snapshot) {
        pending.set(snapshot);
        try {
            worker.execute(this::flush);
        } catch (RejectedExecutionException e) {
            LOG.log(Level.FINE, "Cart changed after autosave was stopped; not saved", e);
        }
    }

    /** Runs on the worker thread: writes the newest snapshot, if there is one. */
    private void flush() {
        List<CartLine> latest = pending.getAndSet(null);
        if (latest == null) return; // an earlier task already wrote this change
        try {
            store.save(latest);
            writes.incrementAndGet();
            if (LOG.isLoggable(Level.FINE)) LOG.fine("Cart saved (" + latest.size() + " lines)");
        } catch (CartStorageException e) {
            LOG.log(Level.WARNING, "Cart autosave failed; the cart stays in memory", e);
        }
    }

    /** @return how many times the file was written (used by the tests) */
    public int writeCount() {
        return writes.get();
    }

    /**
     * Waits until every save already asked for has finished. Used by tests and before shutdown.
     *
     * @param timeoutMillis the longest time to wait
     * @return true if the worker finished in time
     * @throws InterruptedException if the waiting thread is interrupted
     */
    public boolean awaitIdle(long timeoutMillis) throws InterruptedException {
        if (worker.isShutdown()) return worker.awaitTermination(timeoutMillis, TimeUnit.MILLISECONDS);
        try {
            worker.submit(() -> { }).get(timeoutMillis, TimeUnit.MILLISECONDS);
            return true;
        } catch (ExecutionException | TimeoutException e) {
            LOG.log(Level.WARNING, "Cart autosave did not finish in time", e);
            return false;
        }
    }

    /** Finishes the last save and stops the worker thread (called when the ViewModel is cleared). */
    public void shutdown() {
        worker.shutdown();
        try {
            if (!worker.awaitTermination(SHUTDOWN_WAIT_SECONDS, TimeUnit.SECONDS)) {
                LOG.warning("Cart autosave still busy at shutdown");
            }
        } catch (InterruptedException e) {
            LOG.log(Level.WARNING, "Interrupted while finishing the cart autosave", e);
            Thread.currentThread().interrupt();
        }
    }
}
