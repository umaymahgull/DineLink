# Specifications in code (preconditions, postconditions, invariants)

**How the checks are written**

- **Preconditions** (bad input from the caller): an explicit `if` that throws `IllegalArgumentException`.
- **Postconditions and invariants** (the method's own promise): `Contract.ensure(condition, "rule")` (`core/util/Contract.java`), which throws `IllegalStateException`.

**Why not `assert`?** Android never switches assertions on inside the app, so an `assert` line would only run in the unit tests. `Contract.ensure` has the same meaning as the `assert` lines in the brief's example, but it also runs on the phone. Unit tests run with assertions on as well (`enableAssertions = true` in `core/build.gradle`).

| # | Method | Precondition | Postcondition / invariant | Tested in |
| --- | --- | --- | --- | --- |
| 1 | `BillCalculator.computeBill(...)` | `orders != null`, `tipPercent >= 0`, `customTipAmount >= -1` | `total == subtotal + serviceCharge + tax + tipAmount`; the shares add up to `total` | `SpecificationTest`, `BillCalculatorTest` |
| 2 | `BillCalculator.splitShares(...)` | (none) | at least one share, and the shares add up exactly to `total` | `SplitStrategyTest`, `BillCalculatorTest` |
| 3 | `PrepEstimator.computeRunningAverage(...)` | `actualSeconds > 0` | `samples` grows by exactly 1; the new average lies between the old average and `actualSeconds`; the old object is unchanged | `SpecificationTest`, `PrepEstimatorTest` |
| 4 | `Cart.add(line)` | `line != null` and `1 <= line.qty <= 20` | the item count grows by at most `line.qty`; a new line always adds items | `CartTest` |
| 5 | `Cart` (class invariant) | (n/a) | every line's quantity is from 1 to 20, and no two lines are the same dish, size and note. Checked after `add` and `changeQty`; `replaceAll` repairs loaded data to keep it true | `CartTest` |
| 6 | `OrderBuilder.build()` | session, table and placedBy were set (otherwise `IllegalStateException`); cart not empty, at most 30 lines, everything available (otherwise `OrderValidationException`) | one order item per cart line; `subtotal` = Σ qty × unitPrice | `OrderBuilderTest` |
| 7 | `OrderLifecycle.requireTransition(from, to)` | `to` must be an allowed next status of `from` (otherwise `IllegalOrderTransitionException`) | (n/a) | `OrderLifecycleTest` |

## Example: `computeBill`

```java
// preconditions
if (orders == null) throw new IllegalArgumentException("orders must not be null");
if (tipPercent < 0) throw new IllegalArgumentException("tipPercent must be 0 or more");
if (customTipAmount < NO_CUSTOM_TIP) throw new IllegalArgumentException("customTipAmount must be -1 or more");

... work out subtotal, service, tax, tip, total, split ...

// postconditions and invariant
Contract.ensure(bill.total == bill.subtotal + bill.serviceCharge + bill.tax + bill.tipAmount,
        "total = subtotal + service + tax + tip");
Contract.ensure(sum(bill.shares) == bill.total, "shares add up to the total");
```

## Example: `Cart.add` (thread-safe, with invariant)

```java
if (line == null || line.qty < MIN_QTY || line.qty > MAX_QTY) {
    throw new IllegalArgumentException("A cart line needs a quantity from 1 to " + MAX_QTY);
}
synchronized (this) {
    int before = count();
    ... merge or add ...
    Contract.ensure(count() <= before + line.qty, "count grows by at most line.qty");
    Contract.ensure(invariantHolds(), "every quantity is from 1 to 20");
}
```
