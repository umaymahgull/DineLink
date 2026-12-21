# DineLink v1.0.0

First stable release for SE 321. Paste this text into the GitHub Release page and attach `DineLink-1.0.0.apk`.

## New features
- Six design patterns: Builder (`OrderBuilder`), Factory (`CartLineFactory`, `SplitStrategies`), Adapter (`FirestoreListeners`), Strategy (bill split), State (order lifecycle), Observer (`Cart` to ViewModel and autosaver).
- Background cart autosave on its own thread (`CartAutoSaver`); the cart is kept in `cart.json` and survives a restart. Carts saved by older versions are moved over once.
- Custom exceptions `OrderValidationException`, `IllegalOrderTransitionException` and `CartStorageException`.
- Preconditions, postconditions and invariants in `BillCalculator`, `PrepEstimator`, `Cart` and `OrderBuilder`.
- `SalesReport`: owner dashboard numbers worked out with Java streams.
- 128 unit tests, JaCoCo core-logic coverage of 93.6 % and a 70 % coverage gate in CI.

## Changes
- Logging uses `java.util.logging` everywhere.
- Waiter and kitchen buttons check the order state first; a stale tap shows "This order has already moved on".
- Long methods split up, duplicated UI code moved into shared classes, magic numbers replaced by constants.
- Best-seller ties on the dashboard are sorted by name, so the list no longer jumps between refreshes.

## Fixed bugs
- Exceptions that were silently swallowed (cart save and load, TheMealDB parsing, install referrer, QR drawing) are now handled and logged.
- A restricted API call in Google sign-in that made Android Lint fail (D-11).
- Full list: `docs/defects.md` (D-01 to D-11).

## Known issues
- Notifications only arrive while the app is open (server push needs a paid Firebase plan).
- Payments are recorded only; no real money is taken.
- AI menu assistant, voice ordering, AI review insights and menu translation are future scope.

## How to run
1. On an Android 7.0 or newer phone: copy `DineLink-1.0.0.apk` to the phone, open it and allow installing from this source. Or run `adb install DineLink-1.0.0.apk`.
2. Open **DineLink**. The welcome screen offers **Guest**, **Customer sign in** and **Staff sign in**.
3. To build it yourself or set up your own Firebase project, follow `HOW_TO_RUN.md`.
4. To run the tests: `./gradlew :core:testDebugUnitTest` and `./gradlew :core:jacocoCoreLogicCheck`.
