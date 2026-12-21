---
title: "DineLink: QR Code Restaurant Ordering"
subtitle: "SE 321 Semester Project: Final Report (Construction, Testing, Refactoring, Release)"
---

|  |  |
| --- | --- |
| **Course** | SE 321, Fall 2026 |
| **Project** | DineLink, version 1.0.0 |
| **Team members** | *[Name 1 (Roll No.)], [Name 2 (Roll No.)], ...* |
| **Repository** | *[GitHub link]* |
| **Release** | *[GitHub Release v1.0.0 link]* |
| **Date** | December 2026 |

# 1. Introduction

DineLink is a QR-code ordering system for a restaurant. A guest scans the QR code on the table, joins the table with a PIN, browses the menu, orders, follows the order live, calls the waiter, splits the bill and leaves a review. The staff side gives the waiter a floor map and order queue, the kitchen a ticket board with timers, and the owner screens for the menu, tables, QR codes, staff, deals and a sales dashboard.

The product was designed first (requirements, UML and a build specification). This report covers the remaining phases of the SE 321 project: **construction with design patterns (A), testing and coverage (B), refactoring and quality (C), continuous integration and release (D), and documentation (E)**. Each section says what was done, shows the evidence, and points to the file in the repository where the detail is.

**Technology.** Java 17 and XML layouts in Android Studio, Gradle build, Firebase Authentication and Cloud Firestore (free Spark plan), JUnit 4, JaCoCo, Checkstyle, PMD, SpotBugs and GitHub Actions.

**A note on the GUI.** The brief describes a Swing GUI. DineLink was designed and approved as an Android app, so its screens are Android Activities and Fragments. The MVC and Observer requirement is met in the Android way (section 3.2), and the executable-JAR step of Phase D is met with an installable APK (section 8).

# 2. Design summary

## 2.1 Modules

The project is one Android Studio project with three Gradle modules.

| Module | Role | Main contents |
| --- | --- | --- |
| `core` | Android library shared by everything | models, one repository per Firestore collection, bill, order, cart and report logic, exceptions, utilities, shared UI helpers |
| `guest` | **the app** (`com.dinelink.guest`) | welcome screen, guest and customer screens (menu, cart, orders, bill, account) |
| `staff` | library packaged inside the app | waiter, kitchen and owner screens |

All business rules sit in `core`, in plain Java packages that do not need a phone to be tested. The screens only display data and forward taps.

| Package in `core` | Responsibility |
| --- | --- |
| `model` | Firestore model classes (`Order`, `MenuItem`, `Bill`, `CartLine` and others) |
| `data` | repositories and the `FirestoreListeners` adapter |
| `order` | order State objects, `OrderLifecycle` and `OrderBuilder` |
| `bill` | bill split strategies and their factory |
| `cart` | observable `Cart`, `CartLineFactory`, `CartStore` (file) and `CartAutoSaver` (background thread) |
| `report` | `SalesReport`: dashboard numbers with streams |
| `exception` | three custom exceptions |
| `util` | `BillCalculator`, `PrepEstimator`, `Contract`, formatting helpers |

## 2.2 Features

The must-have features of the specification are built: QR entry, table join with PIN, menu with search and allergen filter, cart and order, staff registration and approval, floor map, kitchen board, live order tracking, call waiter, owner menu and table management with QR generation, bill with tip and split, reviews, order history, deals and a prep-time estimate. The AI menu assistant, voice ordering and review insights were removed from this version and listed as future scope, to keep the project small enough to explain in full. Menu translation (an optional "Could" item) was not built. The full feature table is in the README.

# 3. Phase A: Construction and patterns

## 3.1 Design patterns

Six patterns are used. Each one replaced a real problem in the code, and the "before" state is described in `docs/patterns.md` and in the refactoring report.

| Pattern | Category | Classes | Problem it solves |
| --- | --- | --- | --- |
| Builder | Creational | `OrderBuilder` | One 59-line method built the order map and checked everything inline. Each part now has a named step and `build()` validates the order. |
| Factory | Creational | `CartLineFactory`, `SplitStrategies` | Cart lines were created in two places in two ways. One factory now makes dish lines and deal lines, and a second one turns a split-mode string into a strategy object. |
| Adapter | Structural | `FirestoreListeners`, `DataCallback` | Firestore needs an `EventListener`, the screens want a simple callback. The same 8 to 12 lines of conversion and error handling were repeated **19 times**. |
| Strategy | Behavioral | `SplitStrategy`, `WholeSplit`, `EqualSplit`, `ByPersonSplit` | Bill splitting was an if / else-if chain on a string. Each rule is now a class, so a new mode is a new class. |
| State | Behavioral | `OrderState`, `PendingState` ... `FinalState`, `OrderLifecycle` | Status rules were repeated `if` chains in three classes and nothing stopped an illegal change. Each status now knows its allowed next statuses. |
| Observer (MVC) | Behavioral | `Cart`, `CartListener`, `GuestViewModel`, `CartAutoSaver`, `LiveData` | The cart lived inside a 566-line ViewModel with saving mixed into every change. Now the cart announces each change and its observers react independently. |

The order lifecycle that the State pattern enforces is:

```
pending -> accepted -> cooking -> ready -> served
   |           |
   +-> rejected  +-> cancelled   (cancel is also allowed from pending)
```

Before every status write the waiter and kitchen screens call `OrderLifecycle.requireTransition(from, to)`. An illegal change throws `IllegalOrderTransitionException`, the user sees "This order has already moved on", and nothing is written to Firestore. The Firestore security rules enforce the same arrows on the server, so phone and server agree.

## 3.2 MVC with Observer

The Fragments are the **View**, the ViewModels (`GuestViewModel`, `WaiterViewModel`) are the **Controller**, and `Cart` and the repositories are the **Model**. `Cart` keeps a list of `CartListener`s and calls `onCartChanged(snapshot)` after every change. The ViewModel's listener puts the snapshot in `LiveData`, the Menu and Cart fragments observe that `LiveData` and redraw, and the autosaver's listener writes the file. The view therefore reacts to model changes without the model knowing the view exists, and the fragments contain no business logic.

## 3.3 Specifications in code

Preconditions are explicit `if` checks that throw `IllegalArgumentException`. Postconditions and invariants use `Contract.ensure(condition, rule)`, which throws `IllegalStateException`. This is used instead of `assert` because Android does not switch assertions on in an installed app, so an `assert` would only run in tests (this was defect D-08). Seven methods carry specifications:

| Method | Precondition | Postcondition or invariant |
| --- | --- | --- |
| `BillCalculator.computeBill` | orders not null, tip percent at least 0, custom tip at least -1 | total = subtotal + service + tax + tip; shares add up to total |
| `BillCalculator.splitShares` | none | at least one share; shares add up exactly to total |
| `PrepEstimator.computeRunningAverage` | actual seconds greater than 0 | sample count grows by exactly 1; new average lies between old average and the new value |
| `Cart.add` | line not null, quantity 1 to 20 | count grows by at most the line quantity; class invariant holds |
| `Cart` (invariant) | not applicable | every quantity is 1 to 20; no two lines are the same dish, size and note |
| `OrderBuilder.build` | session, table, placedBy set; cart valid | one item per cart line; subtotal = sum of quantity times unit price |
| `OrderLifecycle.requireTransition` | target must be an allowed next status | not applicable |

## 3.4 Exceptions and logging

Three custom exceptions are used. `OrderValidationException` (checked) is thrown by `OrderBuilder.build()` and its message is shown to the guest, for example "Chicken Karahi is no longer available". `IllegalOrderTransitionException` (unchecked) signals a programming or race-condition problem. `CartStorageException` (checked) wraps `IOException` and `JSONException` from the cart file and is logged, while the cart keeps working in memory.

No catch block is empty. The formerly silent catch blocks (cart save and load, TheMealDB parsing, install referrer, QR drawing, table-number parsing) now handle the problem and log it. All logging uses `java.util.logging` with levels SEVERE (a feature failed completely), WARNING (failed but the app carries on), INFO (normal but notable) and FINE (developer detail). `android.util.Log` and `System.out` are no longer used anywhere in the main code.

## 3.5 Data handling and persistence

Collections are chosen for the job: `List` for ordered cart lines and menus, `Map` for per-dish counts and stats, `Set` for favourites. `SalesReport` uses streams to filter today's and yesterday's billable orders, group counts by hour and rank the top five dishes. Cloud data (menu, tables, orders, bills, reviews) is stored in Firestore. The guest's cart is saved to `cart.json` in the app's private folder as a JSON array with one object per line, so it survives a restart. The format is described in the README.

## 3.6 Concurrent feature: background cart autosave

Every cart change is written to `cart.json` by a worker thread (`CartAutoSaver`, a single-thread executor), so the UI thread never waits for the disk. Race conditions are avoided in five ways:

1. Every method of `Cart` that reads or changes the list is `synchronized`; the listener list is a `CopyOnWriteArrayList`.
2. Listeners receive a **deep, read-only snapshot** made inside the lock, so the worker never sees a half-changed line.
3. The newest snapshot is held in an `AtomicReference` and the worker takes it with `getAndSet(null)`. When the guest taps quickly, several tasks are queued but only the first writes, and it writes the newest cart, so an older cart can never overwrite a newer one.
4. Only the single worker thread writes the file, and each write goes to `cart.json.tmp` first and is then renamed, so a crash cannot leave half a file.
5. Shutdown (`onCleared`) lets queued saves finish for at most two seconds, and a change after shutdown is ignored safely.

`CartTest.add_fromManyThreads_noLostUpdates` starts 8 threads that each add 100 times to one cart and checks that no update is lost.

# 4. Phase B: Testing and coverage

## 4.1 Test suite

The suite has **128 JUnit 4 tests** in `core/src/test/java`, mirroring the main packages. Test names follow `method_condition_expectedResult`, every test asserts a result, and tests are independent (files go in a JUnit `TemporaryFolder`).

| Test class | Tests | Covers |
| --- | ---: | --- |
| `OrderLifecycleTest` | 12 | every allowed and refused status change |
| `OrderBuilderTest` | 12 | line-count partitions, unavailable dish or deal, missing steps |
| `SplitStrategyTest` | 15 | three strategies, factory, rounding remainders, zero totals |
| `CartTest` | 20 | add, merge, cap, quantity changes, observers, snapshots, 8-thread concurrency |
| `CartStoreTest` | 6 | file round trip, missing file, broken JSON, unwritable folder |
| `CartAutoSaverTest` | 4 | background save, latest wins, shutdown, failing disk |
| `CartLineFactoryTest` | 4 | dish line, blank notes, deal line |
| `SalesReportTest` | 9 | counts, sales, busiest hour, top five, ratings |
| `ModelTest` | 10 | helper methods on model classes |
| `SpecificationTest`, `ContractTest` | 11 | preconditions and postconditions |
| `BillCalculatorTest`, `PrepEstimatorTest`, `AllergenMapperTest`, `FormatTest` | 25 | existing tests for bill, prep time, allergens, formatting |
| **Total** | **128** | |

## 4.2 Partitions, boundaries and both testing views

For each important method the input partitions and boundary values are listed in `docs/test-plan.md`. For example, `Cart.add` quantity has the valid partition 1 to 20, invalid partitions of zero or less and 21 or more, and boundaries 0, 1, 20 and 21 are all tested. `OrderBuilder.build` line count is tested at 0, 1, 30 and 31.

**Black-box** tests come from the requirements (bill maths from the mockup, split rules, order limits and messages, dashboard numbers). **White-box** tests exercise every branch: `OrderLifecycleTest` covers every `canMoveTo` branch of every state, and `CartTest` covers both sides of each `if` in `add`, `changeQty`, `remove` and `replaceAll`. Exceptions are checked with `assertThrows`-style tests, including exact messages.

## 4.3 Test-first evidence

The plan lists four test-first pairs (failing test commit followed by the commit that makes it pass): order status transitions, bill split strategies, `OrderBuilder` limits and cart file storage. The commit hashes are recorded in `docs/test-plan.md` once pushed.

## 4.4 Coverage

JaCoCo measures **core-logic line coverage of 93.6 %** (574 of 613 lines; the target is 70 %). GUI and Firebase repository classes are excluded, as the brief allows for GUI code, and the Firestore security rules are tested separately by 13 emulator tests in `firebase/rules-test`. The report is in `docs/coverage/` as HTML, PDF and PNG, and the build fails if coverage drops below 70 % (`jacocoCoreLogicCheck`). Coverage only shows what is untested, so quality also depends on the partitions and assertions above.

## 4.5 Defect log

Eleven defects (D-01 to D-11) were found by code review, SpotBugs, Checkstyle and while writing tests, and are all fixed. The most instructive were: silent catch blocks that hid failures (D-01, D-04, D-05), shared mutable cart lines that the old code handed to the screen (D-02), postconditions written with `assert`, which Android never runs (D-08), and `File.renameTo` not replacing an existing file on Windows (D-09). The log with severities is in `docs/defects.md`.

# 5. Phase C: Refactoring and quality

All tests passed before refactoring started, and the suite was run after every step.

## 5.1 Smells found and fixed

| # | Smell | Where | Technique |
| --- | --- | --- | --- |
| 1 | Duplicated code | 19 repository listeners, three duplicated UI blocks | Extract Class (`FirestoreListeners` adapter, `OrderCardActions`, `OwnerListHeader`) |
| 2 | Long method | `GuestViewModel.placeOrder` (59 lines), `DemoDataSeeder.seed` (79) and four more | Method Object with Builder, Extract Method |
| 3 | Large class | `GuestViewModel` (566 lines) | Extract Class (`Cart`, `CartLineFactory`, `CartStore`, `CartAutoSaver`, `OrderBuilder`) |
| 4 | If-else chains on type | bill split in `BillCalculator`, order status in three classes | Replace Conditional with Polymorphism (Strategy, State) |
| 5 | Feature envy | `DashboardFragment.renderNumbers` used `Order` data more than its own | Move Method into `SalesReport` |
| 6 | Magic numbers | 20, 30, 50, 5, 20 000 and others | Replace with named constants such as `Cart.MAX_QTY`, `OrderBuilder.MAX_LINES` |

A typical before and after, for the dashboard (smell 5):

```java
// before: a Fragment doing business maths
for (Order o : weekOrders) {
    if (o.createdAt == null || !o.isBillable()) continue;
    long t = o.createdAt.toDate().getTime();
    if (t >= today) { ordersToday++; salesToday += o.subtotal; ... }
    ...
}
// after: business maths in core, testable without a phone
SalesReport report = SalesReport.build(weekOrders, startOfDay(0).getTime(),
        startOfDay(-1).getTime(), TimeZone.getDefault());
```

## 5.2 Before and after metrics

| Metric | Before | After |
| --- | ---: | ---: |
| Checkstyle warnings | 332 | 269 |
| PMD violations (all rules) | 541 | 514 |
| PMD violations excluding the one-line-`if` brace style rule | 101 | 77 |
| SpotBugs findings | 80 | 76 |
| Longest method (lines) | 79 | 49 |
| Methods longer than 30 lines | 35 | 31 |
| Duplicated code blocks (PMD CPD) | 8 | 5 |
| Copies of the Firestore listener boilerplate | 19 | 0 |
| Largest logic class (`GuestViewModel`, lines) | 566 | 494 |
| Core-logic line coverage | 58.5 % | 93.6 % |
| Unit tests | 25 | 128 |

The brace-style rule is reported separately because one-line `if` statements are a deliberate style choice of the project (recorded in `DECISIONS.md`). Remaining known smells (a 15-parameter demo-data helper, two screen set-up methods of 45 to 49 lines) are listed in the refactoring report with the reason they were left. Raw tool output is in `docs/quality/before` and `docs/quality/after`.

# 6. Phase D: CI and release

**Continuous integration.** `.github/workflows/build.yml` runs on every push and pull request. It sets up JDK 17 and the Android SDK, then runs the unit tests, the 70 % coverage gate and the debug APK build, and uploads the test and coverage reports and the APK as artifacts. The build is red if any test fails or coverage falls below 70 %. The build badge is shown at the top of the README.

**Release branch and version.** The release is cut on branch `release/1.0.0`, which accepts bug fixes only, and tagged `v1.0.0` with semantic versioning (MAJOR.MINOR.PATCH).

**Deliverable.** Because DineLink is an Android application, the runnable artifact is the installable **APK** (`DineLink-1.0.0.apk`), attached to the GitHub Release, instead of a `java -jar` file. It is installed with `adb install` or by opening the file on an Android 7.0+ phone. The same step the brief asks for, testing on another computer, is done by installing the APK on a second phone.

**Release notes.** `CHANGELOG.md` and the GitHub Release page list new features, changed behaviour, fixed bugs, known issues (notifications only arrive while the app is open, because server push needs a paid Firebase plan) and run instructions.

# 7. Phase E: Documentation and demo

| Item | Location |
| --- | --- |
| README with features, setup, run, data format, team, badge | `README.md` |
| Javadoc for all classes (147 classes, 3 modules) | `docs/javadoc/index.html` |
| One-page user guide | `docs/user-guide.md` |
| Step-by-step setup from Android Studio to a full demo | `HOW_TO_RUN.md` |
| Viva study notes | `VIVA_NOTES.md`, `docs/viva-preparation.md` |
| Demo script (10 to 12 minutes) | `docs/demo-script.md` |

# 8. Lessons learned

- **Write the specification into the code.** Writing preconditions and postconditions made the contract of `computeBill` and `Cart.add` explicit, and the tests then wrote themselves from the partitions.
- **Test what the platform really runs.** `assert` looked right but Android never runs it, so the postconditions would have been silent in the installed app. `Contract.ensure` fixed that, and the same lesson applied to `File.renameTo` on Windows.
- **Pull logic out of the screens.** Moving cart, order and dashboard code from ViewModels and Fragments into plain Java classes in `core` is what made coverage jump from 58.5 % to 93.6 %.
- **A pattern must remove a problem.** The Adapter removed 19 copies of the same code and State removed three scattered if-chains. Patterns that remove nothing were left out.
- **Concurrency needs a story you can tell.** Snapshots, one writer thread and an atomic "latest" reference are simple enough to explain in one minute, which matters in a viva.
- **Measure before you refactor.** Taking the Checkstyle, PMD and SpotBugs reports first meant every claim of improvement has a number behind it, including the metrics that barely moved.
- **Start CI and the release early.** Run the pipeline from the first week, and test the APK on another phone before the last two days.

# 9. Limitations and future scope

Notifications work only while the app is open. Payments are recorded, never processed. The AI menu assistant, voice or chat ordering, AI review insights and menu translation are planned but not built. Android UI classes and the Firestore repositories are covered by the security-rules tests and manual testing rather than by JaCoCo.

# Appendix: deliverables map

See `docs/deliverables-checklist.md` for all 18 items of the brief, each with its file location and status.
