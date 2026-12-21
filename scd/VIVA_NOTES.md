# DineLink – Viva Notes

Plain-language notes to study before the viva: what changed in this version, and how the app talks
to Firebase.

---

## 1. What changed in this version (14 Dec 2026)

| Change | What was done | Where to look |
| --- | --- | --- |
| **AI removed (future scope)** | The AI menu assistant ("Ask AI" button), voice/chat ordering and the owner's "Generate insights" card are gone. The `firebase-ai`, `guava` and `reactive-streams` libraries were removed from Gradle, plus the `insights` collection and the `aiCalls` counter (also removed from `firestore.rules`). README lists them under *Future scope*. | `README.md` → Future scope |
| **Simpler Firebase code** | The `ServiceLocator` and `Fs` helper classes were deleted. Every repository is now a plain class with **static** methods that call `FirebaseFirestore.getInstance()` directly, with a comment on every method. Screens call them like `OrderRepository.placeOrder(order)`. | `core/src/main/java/com/dinelink/core/data/` |
| **Wi-Fi card** | Only the **Copy** password button is left. The "Connect" button, its code and the `CHANGE_NETWORK_STATE` permission were removed. | `OrdersFragment`, `WifiHelper`, `fragment_orders.xml` |
| **Deal details** | Tapping a deal card now opens a bottom sheet with the photo, description, every dish in the deal with quantity and price, "Bought separately" vs "Deal price", **You save Rs …**, and *Add to cart*. | `DealDetailBottomSheet.java`, `sheet_deal_detail.xml` |
| **Back buttons** | Every screen has a back arrow: guest Menu/Orders/Bill/Account tabs, Find your table, staff sign-in, Waiter, Kitchen. The owner toolbar shows the **hamburger** (opens the drawer) on main pages and a **back arrow** on sub-pages (edit dish, categories, import, QR codes). | `GuestMainActivity`, `OwnerActivity`, `WaiterActivity`, `KitchenActivity`, `StaffLaunchActivity`, `EntryActivity` |

Nothing else was removed: ordering, kitchen, waiter, bill, reviews, favourites, QR codes, deals,
TheMealDB import and the dashboard all still work. The debug APK builds and the 25 unit tests pass.

### Round 2 changes (after the first test run)

| Change | What was done | Where to look |
| --- | --- | --- |
| **Deal card** | The gold **+ Add** button now sits in the bottom-right corner of each deal card. Tapping anywhere else on the card opens the deal details. | `item_deal_card.xml` |
| **Add to cart** | In the dish sheet and the deal sheet "Add to cart" is a real filled gold button with a bag icon. | `sheet_item_detail.xml`, `sheet_deal_detail.xml` |
| **Gold buttons** | Filled buttons now use a soft gold gradient, a thin lighter edge, rounded corners, a small shadow and a ripple when tapped (still the same theme colours). | `core/res/drawable/bg_button_gold.xml`, `bg_button_saffron.xml`, `styles.xml` |
| **Food ready → waiter** | When the kitchen taps **Mark ready**, the waiter gets a phone notification (`ReadyOrderNotifier` listens to Firestore for orders with status `ready` while a waiter/owner is signed in), a message on the waiter screen with a **Serve** button, and the order appears at the **top of the waiter's Orders tab** with a green border and a **Mark served** button. Mark served writes `status = "served"`; the guest's order stepper then shows *Served*. | `ReadyOrderNotifier`, `WaiterViewModel.onKitchenOrders`, `OrderQueueFragment`, `StaffOrderCard` |
| **Call waiter** | The confusing bell icon was replaced by a new **waiter + phone** icon with the text "Call waiter" (menu header, Orders header, call sheet, waiter Calls tab, call notifications). | `core/res/drawable/ic_call_waiter.xml` |
| **Find your table** | Back arrow and the phone's back button both return to the welcome screen. | `EntryActivity` |
| **No membership** | "Become a member / Create membership" is gone. There are only **guests** (no account) and **customers** (signed in with email or Google). Texts and buttons say "Customer". | `AccountFragment`, `CustomerAuthActivity`, `activity_welcome.xml` |
| **Google sign-in** | Now uses the "Sign in with Google" button flow (`GetSignInWithGoogleOption`), which always shows Google's account chooser, and shows the real reason when it fails instead of always saying "cancelled". | `GoogleSignInHelper` |
| **Staff home** | After a staff sign-in a **Staff home** screen shows three big cards: **Waiter**, **Kitchen**, **Owner / Admin**. The owner can open all three; a waiter only Waiter; kitchen staff only Kitchen (other cards are greyed out with a lock). The owner's hamburger menu still works. | `StaffHomeActivity`, `activity_staff_home.xml` |

Staff flow now: Welcome → Staff sign in → **Staff home** (choose dashboard) → Waiter / Kitchen / Owner screen
(back arrow returns to Staff home).

---

## 2. The big picture

```
 Android app (Java + XML)                         Firebase (free Spark plan)
 ─────────────────────────                        ──────────────────────────
 Screen (Activity / Fragment)                     Firebase Authentication
     │  calls                                       – anonymous (guests)
     ▼                                              – Google (customers)
 Repository (core/data/…Repository.java)  ─────►   – email + password (staff)
     │  FirebaseFirestore.getInstance()
     │      .collection("orders") …       ─────►   Cloud Firestore (the database)
     ▼                                              collections: users, tables, sessions,
 DataCallback.onData(list)  ◄── live updates ────   orders, menuItems, categories, deals,
     │                                              serviceCalls, bills, reviews, stats, config
     ▼
 Screen shows the data (RecyclerView, TextView …)
```

**Three modules** (Gradle projects inside one Android Studio project):

- `core` – shared code: model classes (`core/model`), **repositories** (`core/data`), helpers, theme.
- `guest` – the app itself: welcome screen + guest/customer screens.
- `staff` – waiter, kitchen and owner screens, packaged inside the same app.

---

## 3. The 3 Firestore operations you need to know

Everything in `core/data` is one of these three patterns.

### a) Listen live (`addSnapshotListener`)
The screen gets the data now **and again every time it changes** (that is how the guest sees
"Cooking" the moment the cook taps Start).

```java
// MenuRepository.observeMenuItems
FirebaseFirestore.getInstance()
        .collection("menuItems")
        .addSnapshotListener((snapshot, error) -> {
            if (error != null) { Log.w("DineLink", "Could not read menu items", error); return; }
            List<MenuItem> items = snapshot.toObjects(MenuItem.class);   // documents → Java objects
            items.sort((a, b) -> Integer.compare(a.sortOrder, b.sortOrder));
            callback.onData(items);                                      // give them to the screen
        });
```

- `toObjects(MenuItem.class)` copies each document's fields into the public fields of `MenuItem`.
- `@DocumentId public String id;` in a model fills the field with the document id.
- The method returns a `ListenerRegistration`. Screens keep it and call `.remove()` when they close
  (`BaseFragment.listen(...)` and the ViewModels' `onCleared()` do this), so no listener keeps running.

### b) Read once (`get()`)
```java
// TableRepository.getTable
FirebaseFirestore.getInstance().collection("tables").document(tableId).get();
```

### c) Write (`set`, `update`, `add`/`document().set`, `delete`, batch)
```java
// OrderRepository.placeOrder  – new document with an automatic id
FirebaseFirestore.getInstance().collection("orders").document().set(order);

// OrderRepository.reject – change one field
FirebaseFirestore.getInstance().collection("orders").document(orderId).update("status", "rejected");
```
- `set(fields, SetOptions.merge())` = save these fields, keep the others.
- `FieldValue.serverTimestamp()` = "use the server's clock" (phone clocks can be wrong).
- **Batch** (`db.batch()` … `batch.commit()`): several writes that succeed or fail **together**.
  Used when opening a table, closing a table and confirming payment.
- **Transaction** (`db.runTransaction`): read-then-write safely. Used only for the cooking-time
  average in `KitchenRepository`.

Writes return a `Task`. Screens add `.addOnSuccessListener(...)` and `.addOnFailureListener(...)`.
`taskA.continueWithTask(t -> taskB)` simply means "when A has finished, start B"
(used in `AuthRepository` and `BillRepository.requestPayment`).

`DataCallback<T>` is a tiny interface with one method, `onData(T data)`, so a repository can hand
the list back to whichever screen asked for it.

---

## 4. Collections and who uses them

| Collection / document | What it stores | Repository | Read by | Written by |
| --- | --- | --- | --- | --- |
| `users/{uid}` | name, email, **role** (guest, customer, pending, waiter, kitchen, owner), allergens to avoid | `UserRepository`, `AuthRepository` | StaffLaunch (routes by role), Guest app (allergen filter), Owner › Staff | Sign-in/registration, Account screen, Owner approves staff |
| `users/{uid}/favourites/{itemId}` | hearts on dishes | `UserRepository` | Menu, Favourites page | Heart button on a dish |
| `config/restaurant` | name, tax %, service %, tip options, bank details | `ConfigRepository` | Menu header, Bill, Kitchen, Waiter, QR codes | Owner › Settings |
| `config/private` | Wi-Fi name/password, "require PIN" | `ConfigRepository` | Waiter (when opening a table) | Owner › Settings |
| `categories/{id}` | "Grills", "Drinks", sort order, active | `MenuRepository` | Guest menu chips, Owner menu | Owner › Menu › Categories |
| `menuItems/{id}` | dish: name, price, photo, allergens, spice, sizes, station, available | `MenuRepository` | Guest menu, item sheet, deal sheet, Owner menu | Owner › Menu (add/edit/delete, sold-out switch), TheMealDB import |
| `deals/{id}` | title, description, `dealPrice`, list of `{itemId, qty}` | `MenuRepository` | Guest menu deal cards + **DealDetailBottomSheet** | Owner › Deals |
| `tables/{T04}` | number, seats, status open/closed, current `sessionId` | `TableRepository` | Guest (is my table open?), Waiter floor map, Owner › Tables | Waiter opens/closes, Owner adds/edits |
| `tables/{T04}/private/session` | the table **PIN** | `TableRepository` | Waiter table sheet | Waiter "Open table" |
| `sessions/{sid}` | one visit to a table: status, Wi-Fi, opened by | `SessionRepository` | Guest (Wi-Fi card, can I order?), Waiter sheet | Waiter opens/closes, payment confirmed |
| `sessions/{sid}/members/{uid}` | guests who joined (name) | `SessionRepository` | Guest, Waiter sheet | Guest "Join table" (rules check the PIN) |
| `orders/{id}` | items, subtotal, table, who ordered, **status**, timestamps | `OrderRepository`, `KitchenRepository` | Guest Orders/Bill/History, Waiter queue, Kitchen board, Dashboard | Guest places/cancels; Waiter accepts/rejects/serves; Kitchen cooking/ready |
| `serviceCalls/{sid_type}` | water / bill / help request | `CallRepository` | Guest (acknowledged?), Waiter Calls tab | Guest "Call waiter"; Waiter acknowledge/resolve |
| `bills/{sid}` | totals, tip, split, payment method, status | `BillRepository` | Guest Bill, Waiter (amber tables, confirm) | Guest "Request payment"; Waiter "Confirm payment" |
| `reviews/{sid_uid}` | 1–5 stars + comment | `BillRepository` | Owner Dashboard (average rating) | Guest after paying |
| `stats/dish_{itemId}` | average real cooking time | `KitchenRepository` | Waiter (estimate "ready in ~N min") | Kitchen "Mark ready" |

---

## 5. One order, start to finish (the story to tell in the viva)

1. **Waiter opens Table 4** → `TableRepository.openTable` (batch): creates `sessions/{new}`, sets
   `tables/T04` to open, saves the PIN in `tables/T04/private/session`.
2. **Guest scans the QR** → `EntryActivity`: `AuthRepository.ensureSignedIn()` (anonymous sign-in +
   `users/{uid}`), then `TableRepository.getTable("T04")`.
3. **Guest joins** with name + PIN → `SessionRepository.joinSession` creates
   `sessions/{sid}/members/{uid}`. The **security rules** compare the PIN; wrong PIN = refused.
4. `GuestViewModel` starts live listeners: restaurant, categories, menu items, deals, table,
   session, members, orders, calls, bill. All screens observe the ViewModel's `LiveData`.
5. **Guest orders** → cart is kept on the phone (SharedPreferences) → "Place order" →
   `OrderRepository.placeOrder` writes `orders/{id}` with `status = "pending"`.
6. **Waiter** sees it (listener on `status == pending`) → **Accept** → `OrderRepository.accept`
   (status `accepted` + estimated ready time from `PrepEstimator`).
7. **Kitchen** board (listener on accepted/cooking/ready) → **Start** → `startCooking` →
   **Ready** → `markReady` (+ updates `stats/dish_…`). Guest gets a "ready" notification, and the
   waiter gets one too (`ReadyOrderNotifier` sees the order turn `ready`).
8. **Waiter** → Orders tab (ready food is on top with a green border) → **Mark served** → `markServed`
   (`status = "served"`); the guest's stepper moves to *Served*.
9. **Guest** → Bill → tip/split/method → **Request payment** → `BillRepository.requestPayment`.
10. **Waiter** → **Confirm payment** → `BillRepository.confirmPayment` (batch: bill paid,
    session closed, table closed). Guest sees the receipt and can leave a review.

Order status: `pending → accepted → cooking → ready → served` (or `rejected` / `cancelled`).

---

## 6. Where the security is

`firebase/firestore.rules` is the real protection. Examples:
- Only a member of the session can place an order for that table, and only while the table is open.
- A guest can only cancel their own order while it is still `pending`.
- Only kitchen staff can move an order to `cooking`/`ready`; only waiters can accept or serve.
- Nobody can make themselves `owner` from the app.

---

## 7. Likely viva questions

- **Why Firestore and not SQLite?** Live updates between many phones (guest, waiter, kitchen) with no
  server code; free Spark plan.
- **How does the guest see the status change instantly?** `addSnapshotListener` on the order query –
  Firestore pushes every change.
- **What is a batch?** Several writes saved all-or-nothing (opening a table touches 3 documents).
- **Why `serverTimestamp()`?** All times come from one clock, so timers and the dashboard are correct.
- **Why sort on the phone?** Lists are small and Firestore would otherwise need a composite index
  for every query + sort.
- **How does the waiter know food is ready?** A Firestore listener on orders with status `ready`
  (`ReadyOrderNotifier` + `WaiterViewModel`) shows a local notification and puts the order on top of
  the Orders tab.
- **Why is AI not in the app?** It is future scope: planned with Firebase AI Logic (Gemini) for a
  menu assistant, voice ordering and review summaries.
- **What is a ViewModel / LiveData?** The ViewModel keeps the Firestore data while the screen rotates;
  LiveData tells the screen when the data changed.
