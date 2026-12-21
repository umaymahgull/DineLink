# Error handling and logging

## Custom exceptions (`core/exception/`)

| Exception | Type | Thrown by | Caught by | What the user sees |
| --- | --- | --- | --- | --- |
| `OrderValidationException` | checked | `OrderBuilder.build()` when the cart is empty, has more than 30 lines, or a dish or deal is no longer available | `GuestViewModel.placeOrder` | The exception message, e.g. "Chicken Karahi is no longer available. Remove it from your cart." |
| `IllegalOrderTransitionException` | unchecked | `OrderLifecycle.requireTransition()` when a status change is not allowed | `WaiterViewModel.canMove`, `KitchenActivity.canMove` | "This order has already moved on." Nothing is written to Firestore. |
| `CartStorageException` | checked | `CartStore.save()` / `load()` when the cart file cannot be written or read, or holds broken JSON (wraps the `IOException` / `JSONException`) | `CartAutoSaver.flush`, `GuestViewModel.readSavedCart` | Nothing. The cart keeps working in memory and the problem is logged. |

**Checked or unchecked?** Problems the user can fix (change the cart) or that the code must plan for (disk full) are **checked**. A programming mistake (a button offered a move the state machine does not allow) is **unchecked**.

## No empty catch blocks

Each of the old silent catch blocks now handles the problem and logs it:

| Where | Before | After |
| --- | --- | --- |
| `GuestViewModel.saveCart` / `loadCart` | `catch (Exception ignored) { }` | Moved into `CartStore` and `CartAutoSaver`; the failure is thrown as `CartStorageException`, caught and logged at WARNING |
| `MealDbImporter.parse` | `catch (Exception ignored)` | `catch (JSONException e)`, logged at WARNING; an empty list is returned |
| `ReferrerHelper` (3 catches) | one was empty, two were silent | each logs at INFO / WARNING, then falls back to "no table" |
| `QrHelper.qr` | `catch (Exception e)` (SpotBugs REC) | narrowed to `WriterException \| IllegalArgumentException`, logged, blank bitmap returned |
| `QrPrintAdapter` | reported failure only | also logged at SEVERE |
| `GuestViewModel.tableNumber` | `catch (Exception e)` | `catch (NumberFormatException e)`, logged at FINE |

## Logging framework: `java.util.logging`

- Every class that logs has `private static final Logger LOG = Logger.getLogger(X.class.getName());`
- On Android, `java.util.logging` output appears in **Logcat**, tagged with the class name.
- Levels used:

| Level | Used for | Example |
| --- | --- | --- |
| `SEVERE` | a user-visible feature failed completely | printing the QR cards failed |
| `WARNING` | something failed but the app carries on | a Firestore read failed, the cart file could not be written, a status change was refused |
| `INFO` | normal but worth knowing | an order was not sent because the cart was invalid; no install referrer |
| `FINE` | developer detail | "Cart saved (3 lines)" |

- `android.util.Log` and `System.out.println` are no longer used for logging anywhere (`grep -rn "android.util.Log\|System.out" */src/main` finds nothing).
- Messages are built with string concatenation only inside `LOG.isLoggable(...)` guards, or with `{0}` parameters, so no text is built for a level that is switched off.
