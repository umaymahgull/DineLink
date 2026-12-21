# Defect log

Defects found while testing and analysing the code during construction and refactoring.
Severity: **High** = wrong money or data loss, **Medium** = a feature fails silently or behaves wrongly, **Low** = code-quality risk with no visible effect yet.

| ID | Severity | Where | Problem | How found | Fix | Status |
| --- | --- | --- | --- | --- | --- | --- |
| D-01 | Medium | `GuestViewModel.saveCart` / `loadCart` | Empty `catch (Exception ignored)`: a cart that failed to save or load was dropped with no trace, so the cause could never be found | code review, SpotBugs REC | `CartStore` throws `CartStorageException`; the caller logs it at WARNING | Fixed |
| D-02 | Low | `GuestViewModel.addToCart` / `changeQty` | The cart changed `CartLine` objects in place while the previous `LiveData` value still pointed to the same objects (shared mutable state) | code review while writing `CartTest` | `Cart` hands out deep, read-only snapshots | Fixed |
| D-03 | Low | `WaiterViewModel`, `KitchenActivity` | The phone sent any status change; when another phone had already moved the order on, the user only saw a generic "That did not work" after a refused write | review against `firestore.rules` | State pattern: `OrderLifecycle.requireTransition` refuses before writing and shows "already moved on" | Fixed |
| D-04 | Medium | `MealDbImporter.parse` | A malformed TheMealDB answer was swallowed by `catch (Exception ignored)`, so the owner saw "no results" with nothing in the log | SpotBugs REC | `catch (JSONException)` with a WARNING log | Fixed |
| D-05 | Low | `ReferrerHelper` | One empty catch and two silent catches when reading the install referrer | Checkstyle EmptyCatchBlock, SpotBugs DE | each logs at INFO / WARNING | Fixed |
| D-06 | Low | `QrHelper.qr` | Caught every `Exception` though only `WriterException` can happen | SpotBugs REC | narrowed catch + log | Fixed |
| D-07 | Low | 19 repository listeners | `snapshot.toObjects(...)` would throw `NullPointerException` if Firestore ever sent `error == null` and `snapshot == null` | review while writing the adapter | `FirestoreListeners` checks for a null snapshot once for all of them | Fixed |
| D-08 | Low | `BillCalculator`, `PrepEstimator` | First version of the postconditions used `assert`, which Android never runs, so they would only be checked in tests | SpotBugs AA | `Contract.ensure(...)` runs everywhere | Fixed |
| D-09 | Low | `CartStore.save` | `File.renameTo` does not replace an existing file on Windows, so unit tests run in Android Studio on Windows would fail | review | falls back to delete-then-rename | Fixed |
| D-10 | Low | `DashboardFragment` | Best-seller ties were ordered by `HashMap` order, so the list could change between refreshes | writing `SalesReportTest` | ties are sorted by dish name | Fixed |
| D-11 | Low | `GoogleSignInHelper` | Called `GetCredentialException.getType()`, a restricted androidx API; Android Lint reported 2 errors, so `lintDebug` failed | Android Lint (RestrictedApi) | logs the exception itself; the user message falls back to the exception's class name | Fixed |

To log new bugs, open a GitHub Issue labelled `bug` with a severity label (`sev:high`, `sev:medium`, `sev:low`) and copy it into this table.
