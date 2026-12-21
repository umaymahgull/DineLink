# Code smell and refactoring report (Phase C)

All 25 existing unit tests passed before the refactoring started. After every step the full suite was run again and the debug APK was rebuilt. At the end: **128 tests, 0 failures**, APK builds. Behaviour seen by guests and staff is unchanged, apart from the clearer messages listed in `docs/defects.md`.

## Before and after metrics

Tools and settings are in `config/quality/README.md`; raw reports are in `docs/quality/before` and `docs/quality/after`.

| Metric | Before | After | Change |
| --- | ---: | ---: | --- |
| Checkstyle warnings (`config/quality/checkstyle.xml`) | 332 | 269 | −63 (−19 %) |
| PMD violations, quickstart rules (all) | 541 | 514 | −27 |
| PMD violations, excluding the one-line-`if` brace style rule ¹ | 101 | 77 | −24 (−24 %) |
| SpotBugs findings (all priorities) | 80 | 76 | −4 (all REC / DE "caught Exception" findings gone) |
| Longest method (lines) | 79 (`DemoDataSeeder.seed`) | 49 (`GuestMainActivity.onCreate`) | −38 % |
| Methods longer than 30 lines | 35 | 31 | −4 |
| Duplicated code blocks (PMD CPD, ≥ 60 tokens) | 8 | 5 | −3 |
| Copies of the Firestore listener boilerplate ² | 19 | 0 | replaced by one adapter |
| Checkstyle magic numbers | 196 | 172 | −24 |
| Checkstyle cyclomatic complexity > 10 | 21 | 17 | −4 |
| Largest logic class (`GuestViewModel`) | 566 lines | 494 lines | cart, file and order-building code moved out |
| Line coverage, core logic (JaCoCo) | 58.5 % | **93.6 %** | +35 points |
| Unit tests | 25 | 128 | +103 |

¹ `ControlStatementBraces` (437 of the PMD hits) flags one-line `if (x) return;` statements. That style is used on purpose throughout the project (see DECISIONS.md) and was left as it is, so the second PMD row shows the other rules on their own.
² Each copy was 8–12 lines, below CPD's 60-token threshold, so CPD did not count them.

---

## Smell 1: Duplicated code (repository listeners)

- **Where:** `MenuRepository`, `OrderRepository`, `TableRepository`, `UserRepository`, `ConfigRepository`, `SessionRepository`, `CallRepository`, `BillRepository`, `KitchenRepository` (19 methods).
- **Problem:** every `observe…` method repeated the same error check, logging, null check, conversion and sort. A change to the error handling meant 19 edits.
- **Refactoring:** *Extract Class* into one **Adapter**, `FirestoreListeners`.

Before (`TableRepository.observeTables`):

```java
.addSnapshotListener((snapshot, error) -> {
    if (error != null) {
        Log.w("DineLink", "Could not read tables", error);
        return;
    }
    List<DiningTable> tables = snapshot.toObjects(DiningTable.class);
    tables.sort((a, b) -> Integer.compare(a.number, b.number));
    callback.onData(tables);
});
```

After:

```java
.addSnapshotListener(FirestoreListeners.list(DiningTable.class, "tables",
        Comparator.comparingInt((DiningTable t) -> t.number), null, callback));
```

The same kind of change removed three duplicated UI blocks: `OrderCardActions` (Orders queue and table sheet), `OwnerListHeader` (five owner pages) and `StaffSession.showAccountMenu` (waiter and kitchen screens). CPD duplicated blocks went from 8 to 5.

## Smell 2: Long method (`GuestViewModel.placeOrder`, 59 lines)

- **Problem:** one method checked the cart, the table, the rate limit and the line limit, checked every dish and deal, built the item maps, built the order map, sent it and handled the result.
- **Refactoring:** *Replace Method with Method Object*, using a **Builder** (`OrderBuilder`) and *Extract Method* (`send`, `dishAvailable`, `dealActive`).

Before (part):

```java
for (CartLine l : lines) {
    if (l.itemId.startsWith("deal:")) {
        if (!dealActive(l.itemId.substring(5))) { result.done(false, l.name + " is no longer available..."); return; }
    } else {
        MenuItem m = findItem(l.itemId);
        if (m == null || !m.isAvailable) { result.done(false, l.name + " is no longer available..."); return; }
    }
    Map<String, Object> it = new HashMap<>();
    it.put("itemId", l.itemId);
    ... 7 more puts ...
}
Map<String, Object> order = new HashMap<>();
order.put("sessionId", joinedSessionId);
... 8 more puts ...
```

After:

```java
try {
    order = new OrderBuilder().session(joinedSessionId).table(t.id, t.number)
            .placedBy(uid, myName()).lines(cartModel.snapshot()).note(note)
            .dishAvailable(this::dishAvailable).dealActive(this::dealActive)
            .build();
} catch (OrderValidationException e) {
    result.done(false, e.getMessage());
    return;
}
send(order, now, result);
```

The same *Extract Method* treatment was applied to `DemoDataSeeder.seed` (79 lines → five `seed…` steps), `DealsFragment.edit` (60 → `addDishRow`, `changeDishQty`, `save`), `MenuItemEditFragment.save` (56 → `validationError`, `negativeSizeError`, `sizeFields`, `dishFields`) and `DashboardFragment.renderNumbers` (54 → three render methods plus `SalesReport`).

## Smell 3: Large class (`GuestViewModel`, 566 lines)

- **Problem:** one class handled table and session listening, membership, notifications, cart rules, JSON saving, deal lines and order building.
- **Refactoring:** *Extract Class*. The new `Cart` (model and observable), `CartLineFactory`, `CartStore` (file I/O) and `CartAutoSaver` (background saving) take the cart work; `OrderBuilder` takes the order building. The ViewModel's public methods are unchanged, so no screen had to change.

Before:

```java
private void saveCart(List<CartLine> list) {
    JSONArray arr = new JSONArray();
    try {
        for (CartLine l : list) { JSONObject o = new JSONObject(); o.put("itemId", l.itemId); ... }
    } catch (Exception ignored) {
        // nothing useful to do; the cart simply is not saved
    }
    Prefs.putString(getApplication(), Prefs.CART_JSON, arr.toString());
}
```

After:

```java
public void addToCart(CartLine line) {
    cartModel.add(line);      // Cart tells its observers; CartAutoSaver writes cart.json in the background
}
```

## Smell 4: Switch / if-else chains on type

**(a) Bill split** in `BillCalculator.splitShares`, replaced by a **Strategy** (*Replace Conditional with Polymorphism*).

Before:

```java
if (SplitMode.EQUAL.equals(mode)) {
    ... equal maths ...
} else if (SplitMode.BY_PERSON.equals(mode) && memberSubtotals != null && !memberSubtotals.isEmpty()) {
    ... by-person maths ...
} else {
    shares.add(total);
}
```

After:

```java
List<Integer> shares = new ArrayList<>(
        SplitStrategies.forMode(mode).split(total, subtotal, count, memberSubtotals));
```

**(b) Order status** checks in three classes, replaced by **State**.

Before (`GuestViewModel.activeOrderCount`):

```java
if (OrderStatus.PENDING.equals(o.status) || OrderStatus.ACCEPTED.equals(o.status)
        || OrderStatus.COOKING.equals(o.status) || OrderStatus.READY.equals(o.status)) n++;
```

After:

```java
return list == null ? 0 : (int) list.stream().filter(Order::isActive).count();
```

## Smell 5: Feature envy (`DashboardFragment.renderNumbers`)

- **Problem:** the view class looped over `Order` fields (time, status, subtotal, items) to work out the business numbers, then drew them. It used `Order`'s data far more than its own, and could not be unit-tested.
- **Refactoring:** *Move Method* into `core/report/SalesReport`, rewritten with streams. The fragment only displays the result.

Before:

```java
for (Order o : weekOrders) {
    if (o.createdAt == null || !o.isBillable()) continue;
    long t = o.createdAt.toDate().getTime();
    if (t >= today) { ordersToday++; salesToday += o.subtotal; ... perHour[...]++; }
    else if (t >= yesterday) { ordersYesterday++; }
    for (OrderItem it : o.items) { Integer n = dishCounts.get(it.name); dishCounts.put(it.name, (n == null ? 0 : n) + it.qty); }
}
```

After:

```java
SalesReport report = SalesReport.build(weekOrders, startOfDay(0).getTime(),
        startOfDay(-1).getTime(), TimeZone.getDefault());
renderOrdersAndSales(b, report);
renderBusiestHour(b, report);
renderBestSellers(b, report);
```

## Smell 6: Magic numbers

- **Refactoring:** *Replace Magic Number with Symbolic Constant*.

| Number | Meaning | Constant |
| --- | --- | --- |
| `20` | most of one dish in the cart | `Cart.MAX_QTY` |
| `20_000` | ms between two orders | `GuestViewModel.MIN_ORDER_GAP_MS` |
| `30` | most lines in one order | `OrderBuilder.MAX_LINES` |
| `50` | orders in the history list | `OrderRepository.HISTORY_LIMIT` |
| `5` | best sellers shown | `SalesReport.TOP_DISHES` |
| `10`, `23` | first and last chart hour | `DashboardFragment.CHART_FIRST_HOUR / CHART_LAST_HOUR` |
| `1`, `180`, `10`, `999` | prep-time limits, default, sort order of a new dish | `MenuItemEditFragment.MIN_PREP / MAX_PREP / DEFAULT_PREP / NEW_ITEM_SORT_ORDER` |
| `10` | most of one dish in a deal | `DealsFragment.MAX_DISH_QTY_IN_DEAL` |
| `-1` | "no custom tip" | `BillCalculator.NO_CUSTOM_TIP` |

## Smells that remain (known, left on purpose)

- `DemoDataSeeder.item(...)` has a long parameter list (15). It is only used to write demo data. A parameter object would add a class just to fill it with the same 15 values.
- A few screen set-up methods (`GuestMainActivity.onCreate`, `CategoryManagementFragment.onViewCreated`) are still 45–49 lines of view wiring.
- One-line `if` statements without braces (PMD `ControlStatementBraces`): the project's chosen style.

## Suggested commit sequence (one refactoring per commit)

```
refactor: extract FirestoreListeners adapter from repositories
refactor: replace bill split if-chain with SplitStrategy
refactor: introduce OrderState / OrderLifecycle for status rules
refactor: extract Cart, CartStore and CartAutoSaver from GuestViewModel
refactor: build orders with OrderBuilder
refactor: move dashboard numbers into SalesReport
refactor: extract OrderCardActions, OwnerListHeader and account menu
refactor: split DemoDataSeeder.seed, DealsFragment.edit, MenuItemEditFragment.save
refactor: replace magic numbers with constants
fix: log instead of swallowing exceptions; use java.util.logging
```
