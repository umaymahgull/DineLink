# Design patterns used in DineLink

Every pattern below fixes a problem that existed in the code before the refactor. The "Before" column says what that problem was.

| Pattern | Category | Classes involved | Problem it solves |
| --- | --- | --- | --- |
| **Builder** | Creational | `order/OrderBuilder` ← `GuestViewModel.placeOrder` | An order document needs eight parts plus two availability checks. Before, one 59-line method built a `Map` and checked everything inline. Now each part has a named step and `build()` checks the order before returning it. |
| **Factory** | Creational | `cart/CartLineFactory`, `bill/SplitStrategies` | Cart lines were built in two places in two different ways (a dish line and a deal line). Now one factory creates both. `SplitStrategies.forMode()` turns the saved split-mode string into the right strategy object. |
| **Adapter** | Structural | `data/FirestoreListeners`, `data/DataCallback`, all `*Repository` classes | Firestore wants an `EventListener<QuerySnapshot>`; our screens want a simple `DataCallback<List<T>>`. Before, every repository repeated the same 8–12 lines of conversion and error handling (**19 copies**). The adapter does it once and logs every read error the same way. |
| **Strategy** | Behavioral | `bill/SplitStrategy`, `WholeSplit`, `EqualSplit`, `ByPersonSplit`, `util/BillCalculator` | Splitting the bill was an `if / else-if` chain on the split-mode string. Each split rule is now its own class, and adding a mode means adding a class instead of editing the chain. |
| **State** | Behavioral | `order/OrderState`, `AbstractOrderState`, `PendingState`, `AcceptedState`, `CookingState`, `ReadyState`, `FinalState`, `OrderLifecycle`, `model/Order` | Order status rules were repeated `if` chains on status strings in `Order.isBillable`, `GuestViewModel.activeOrderCount` and `WaiterViewModel.busyTicketsAtStations`. Nothing on the phone stopped an illegal change such as "served" straight from "pending". Each status is now an object that knows its allowed next statuses. |
| **Observer** (+ MVC) | Behavioral | `cart/Cart` (subject), `cart/CartListener`, `GuestViewModel` and `cart/CartAutoSaver` (observers); `LiveData` in both ViewModels | The cart used to live inside the 566-line ViewModel, and saving was mixed into every change. Now the cart announces each change: the ViewModel pushes it to the screens, and the autosaver writes it to a file. Neither one knows about the other. |

---

## How each one works (for the viva)

### 1. Builder: `OrderBuilder`

```java
Map<String, Object> order = new OrderBuilder()
        .session(joinedSessionId)
        .table(t.id, t.number)
        .placedBy(uid, myName())
        .lines(cartModel.snapshot())
        .note(note)
        .dishAvailable(this::dishAvailable)
        .dealActive(this::dealActive)
        .build();          // throws OrderValidationException with the guest's message
```

- Each setter returns `this`, which is why the calls can be chained.
- `build()` checks the order before creating it: no empty cart, at most 30 lines, every dish and deal still available. If one is missing it throws `OrderValidationException`, and the guest sees the message.
- If a required step is missing (no session, table or placedBy), `build()` throws `IllegalStateException`. That is a programmer error, not something the guest did.

### 2. Factory: `CartLineFactory` and `SplitStrategies`

- `CartLineFactory.fromMenuItem(...)`: the unit price includes the size change, and a blank note becomes null.
- `CartLineFactory.fromDeal(...)`: one line at the deal price, with the deal's dishes written into the note for the kitchen.
- `SplitStrategies.forMode("equal")` returns the `EqualSplit` object. Null or an unknown mode gives `WholeSplit`. Strategies keep no state, so one shared instance of each is enough.

### 3. Adapter: `FirestoreListeners`

Before (repeated 19 times, here from `ConfigRepository`):

```java
.addSnapshotListener((snapshot, error) -> {
    if (error != null) {
        Log.w("DineLink", "Could not read config/restaurant", error);
        callback.onData(new Restaurant());
        return;
    }
    Restaurant restaurant = null;
    if (snapshot != null && snapshot.exists()) restaurant = snapshot.toObject(Restaurant.class);
    callback.onData(restaurant != null ? restaurant : new Restaurant());
});
```

After:

```java
.addSnapshotListener(FirestoreListeners.document(Restaurant.class, "config/restaurant",
        Restaurant::new, Restaurant::new, callback));
```

The *target* interface is Firestore's `EventListener`, the *adaptee* is our `DataCallback`, and `FirestoreListeners` is the adapter between them. There are four adapter methods: `list` (plain list), `list` with a sort order and an error fallback, `query` with a custom conversion (used for favourites → `Set`, stats → `Map`), and `document`.

### 4. Strategy: bill split

```java
List<Integer> shares = SplitStrategies.forMode(mode).split(total, subtotal, count, memberSubtotals);
```

`BillCalculator` does not know how a split works; it only asks the strategy. Every strategy guarantees the same thing: the shares add up exactly to the total. `SplitStrategyTest` checks this.

### 5. State: order lifecycle

```
pending ──accept──▶ accepted ──start──▶ cooking ──ready──▶ ready ──serve──▶ served
   │                    │
   ├──reject──▶ rejected│
   └──cancel──▶ cancelled ◀──cancel──┘
```

- `OrderLifecycle.of(order.status)` returns the state object. `order.state()`, `order.isBillable()` and `order.isActive()` all use it.
- Before every status write, `WaiterViewModel` and `KitchenActivity` call `OrderLifecycle.requireTransition(from, to)`. An illegal change throws `IllegalOrderTransitionException`. The screen then shows "This order has already moved on" and **nothing is written** to Firestore.
- The same arrows are enforced on the server by `firebase/firestore.rules`, so the phone and the server agree.

### 6. Observer and MVC

```
 VIEW (Fragments)  ──calls──▶  CONTROLLER (GuestViewModel)  ──changes──▶  MODEL (Cart)
        ▲                                                                       │
        └──────────── LiveData<List<CartLine>> ◀── onCartChanged(snapshot) ─────┤
                                                                                 └──▶ CartAutoSaver (writes cart.json)
```

- `Cart` keeps a list of `CartListener`s and calls `onCartChanged(snapshot)` after every change.
- The ViewModel's listener puts the snapshot into `LiveData`. The Menu and Cart fragments observe that LiveData and redraw, so the view reacts to model changes through Observer, as the brief asks.
- The fragments hold no business logic. They call ViewModel methods (`addToCart`, `changeQty`, `placeOrder`) and display what they get back.

> **Note on the GUI requirement.** The brief describes a Swing desktop GUI. DineLink was designed and approved as an Android app, so its GUI is Android Activities and Fragments. The MVC + Observer requirement is met the Android way: Fragment = View, ViewModel = Controller, Cart and repositories = Model, and `LiveData` / `CartListener` = Observer.
