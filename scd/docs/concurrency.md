# Concurrent feature: background cart autosave

**What it does.** Each time the guest adds a dish or taps + / − in the cart, the cart is saved to `cart.json` in the app's private files folder. The saving happens on a background thread, `CartAutoSaver`, so the UI thread never waits for the disk. The cart survives the app being closed or the phone restarting. Carts saved by the old version in SharedPreferences are moved into the file once.

**Threads involved**

- **Main (UI) thread:** changes the cart (`Cart.add`, `changeQty`, `remove`, `clear`) and gets the observer callbacks.
- **`cart-autosave` worker:** one thread from `Executors.newSingleThreadExecutor()`. It writes the file.

**Shared data and how races are avoided**

1. **The cart list.** Every method of `Cart` that reads or changes the list is `synchronized` on the cart, so a change and a read can never overlap. The listener list is a `CopyOnWriteArrayList`, so it can be walked while a listener is being added.
2. **What the worker reads.** Listeners never get the live list. They get a **deep, read-only copy** made inside the lock (`snapshot()` copies every `CartLine` and wraps the list with `Collections.unmodifiableList`). The worker therefore cannot see a line half-way through a change. The old version handed the screens the same mutable `CartLine` objects that it kept changing.
3. **Which snapshot gets written.** The newest snapshot is kept in an `AtomicReference`. The worker takes it with `getAndSet(null)`, which is atomic. When the guest taps quickly, several save tasks are queued, but the first one writes the newest cart and the rest find `null` and do nothing. An older cart can never overwrite a newer one.
4. **The file itself.** Only the single worker thread ever writes it, so two writes cannot interleave. Each write goes to `cart.json.tmp` first and is then renamed, so a crash never leaves a half-written file.
5. **Shutdown.** `GuestViewModel.onCleared()` calls `autoSaver.shutdown()`. Queued saves finish (waiting at most 2 s), then the thread stops. A change after shutdown is ignored safely: the `RejectedExecutionException` is caught and logged.
6. **Updating the screen.** If a listener is ever called off the main thread, `publishCart` uses `LiveData.postValue` instead of `setValue`, so the UI is only touched on the main thread.

**Tests**

- `CartTest.add_fromManyThreads_noLostUpdates`: 8 threads add to the same cart 100 times each. No update is lost and every line ends capped at 20.
- `CartAutoSaverTest`: background save works; after a burst of 50 changes the file holds the *latest* cart; shutdown finishes pending work; a failing disk is logged and the cart keeps working.

The app already had other background work, but that was managed by libraries: Firestore listeners and OkHttp calls deliver their results back on the main thread. The autosaver is the concurrency written for this project.
