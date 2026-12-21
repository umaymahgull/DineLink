# DineLink

![build](https://github.com/OWNER/REPO/actions/workflows/build.yml/badge.svg)
<!-- Replace OWNER/REPO with your GitHub user and repository name once the repo is pushed. -->

QR code restaurant ordering, built with **Java + XML in Android Studio** and **Firebase** (free Spark plan).

One Android Studio project and **one app**. It has three Gradle modules: the app, the staff screens and the shared code.

| Module | What it is |
| --- | --- |
| `core` | Android library with everything shared: models, Firebase repositories (one simple class per Firestore collection), bill / prep-time logic, theme and icons |
| `guest` | **the app** (`com.dinelink.guest`): Welcome screen, guest and customer screens. Includes `staff` |
| `staff` | library with the waiter, kitchen and owner screens, packaged inside the `guest` app |

- **DineLink** (`guest` module): diners scan the table QR, join with a PIN, browse the menu, order,
  follow their order live, call the waiter, open deal details, split the bill and leave a review.
- **DineLink Staff** (`staff` module): the waiter floor map, order queue and calls; the kitchen board;
  and the owner screens (menu, tables and QR codes, staff, dashboard, deals, settings).

**Start here: [HOW_TO_RUN.md](HOW_TO_RUN.md)**, a step-by-step guide from installing Android Studio to a full demo.
Choices made where the specification left room are listed in [DECISIONS.md](DECISIONS.md).

## Features (spec Section 1.2)

| ID | Feature | Status |
| --- | --- | --- |
| F-01 | QR entry: install referrer, App Link, in-app scan, manual table number | Done |
| F-02 | Anonymous sign-in and join table session | Done |
| F-03 | Menu: categories, search, item details, filters | Done |
| F-04 | Cart and place order | Done |
| F-05 | Staff registration, login, owner approval of roles | Done |
| F-06 | Floor map: open/close table, accept/reject orders | Done |
| F-07 | Kitchen board with timers | Done |
| F-08 | Live order status tracking | Done |
| F-09 | Call waiter and waiter call queue | Done |
| F-10 | Owner: menu CRUD, tables setup, table QR generation | Done |
| F-11 | AI menu assistant (text) | Future scope (removed from this version) |
| F-12 | Bill, tip, split calculator, payment request and confirmation | Done |
| F-13 | Reviews (1 to 5 stars + comment) | Done |
| F-14 | Google sign-in linking, order history, favourites, saved allergens | Done |
| F-15 | Wi-Fi card (copy password) | Done |
| F-16 | Table PIN | Done |
| F-17 | Import sample menu from TheMealDB | Done |
| F-18 | Voice / chat order parser (AI) | Future scope (removed from this version) |
| F-19 | Owner dashboard (AI review insights are future scope) | Done |
| F-20 | Prep-time estimate | Done |
| F-21 | Deals / combos (tap a deal for its details) | Done |
| F-22 | Menu translation (ML Kit) | Not built (optional "Could"; see DECISIONS.md) |

## Architecture (SE321 Phase A)

| Package (`core`) | What it holds |
| --- | --- |
| `model` | Firestore model classes (`Order`, `MenuItem`, `Bill`, `CartLine`, ...) |
| `data` | one repository per Firestore collection, plus the `FirestoreListeners` **adapter** |
| `order` | order **State** objects (`OrderLifecycle`) and the order **Builder** |
| `bill` | bill-split **Strategy** classes and their factory |
| `cart` | the observable `Cart` model, `CartLineFactory`, `CartStore` (JSON file) and `CartAutoSaver` (background thread) |
| `report` | `SalesReport`: dashboard numbers worked out with streams |
| `exception` | `OrderValidationException`, `IllegalOrderTransitionException`, `CartStorageException` |
| `util` | `BillCalculator`, `PrepEstimator`, `Contract`, formatting helpers |

The screens follow **MVC with Observer**: Fragments (view) observe `LiveData` in the ViewModels (controller), which change the model (`Cart`, repositories). Details: [docs/patterns.md](docs/patterns.md).

## Data files (persistence)

- **Cloud data** (menu, tables, orders, bills, reviews) is stored in Cloud Firestore. See [VIVA_NOTES.md](VIVA_NOTES.md).
- **The guest's cart** is saved on the phone in `cart.json` in the app's private files folder (`/data/data/com.dinelink.guest/files/cart.json`), so it survives a restart. Format: a JSON array with one object per cart line:

```json
[{"itemId":"item_karahi","name":"Chicken Karahi","unitPrice":1450,"qty":2,"sizeName":"",
  "spiceLevel":3,"notes":"less oil","station":"grill","imageUrl":"dish_karahi","source":"manual"}]
```

Empty strings mean "no value". Deal lines use `itemId` = `deal:<dealId>`. It is written by a background thread ([docs/concurrency.md](docs/concurrency.md)).

## Build, test and run

```bash
./gradlew :guest:assembleDebug            # builds guest/build/outputs/apk/debug/guest-debug.apk
./gradlew :core:testDebugUnitTest         # 128 unit tests
./gradlew :core:jacocoCoreLogicReport     # coverage report: core/build/reports/jacoco/coreLogic/html/index.html
./gradlew :core:jacocoCoreLogicCheck      # fails if core-logic line coverage is under 70 %
```

Install the APK with `adb install guest-debug.apk`, or press **Run** in Android Studio. The first-time Firebase setup is in [HOW_TO_RUN.md](HOW_TO_RUN.md). CI runs the same commands on every push and pull request (`.github/workflows/build.yml`).

## Tests and quality

- `core/src/test/java`: **128 JUnit 4 tests** (bill maths, split strategies, order states, order builder, cart, cart file, background autosave, dashboard report, specifications). Core-logic line coverage is **93.6 %**.
- `firebase/rules-test`: 13 Firestore security-rules tests against the local emulator.
- Submission package: [deliverables checklist](docs/deliverables-checklist.md) · [final report](docs/final-report.pdf) · [Javadoc](docs/javadoc/index.html) · [HTML docs](docs/html/index.html) · [demo script](docs/demo-script.md) · [viva preparation](docs/viva-preparation.md) · [git and release commands](docs/git-workflow.md) · [release notes](docs/RELEASE_NOTES-v1.0.0.md) · [contribution evidence](docs/contribution-evidence.md)
- Phase documents: [patterns](docs/patterns.md) · [specifications](docs/specifications.md) · [error handling](docs/error-handling.md) · [concurrency](docs/concurrency.md) · [test plan](docs/test-plan.md) · [defects](docs/defects.md) · [refactoring report](docs/refactoring-report.md) · [user guide](docs/user-guide.md) · [changelog](CHANGELOG.md)

## Team

| Name | Roll number | Main parts |
| --- | --- | --- |
| | | |

## Future scope

- **AI menu assistant** (ask questions about the menu in plain words, e.g. "something mild, no nuts").
- **Voice / chat ordering** (say or type an order and let the AI fill the cart).
- **AI review insights** on the owner dashboard (summary of what guests praise and complain about).
- Menu translation (ML Kit).

These were planned with Firebase AI Logic (Gemini) and are left out of this version to keep the app
simple. See [VIVA_NOTES.md](VIVA_NOTES.md) for how the app and its Firebase data work.

