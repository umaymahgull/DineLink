# Test plan

**Framework:** JUnit 4.13.2. Tests live in `core/src/test/java`, in the same packages as the main code.
**Run:** `./gradlew :core:testDebugUnitTest` (or right-click `core/src/test/java` → *Run 'Tests'* in Android Studio).
**Coverage:** `./gradlew :core:jacocoCoreLogicReport` → `core/build/reports/jacoco/coreLogic/html/index.html`.
**Firestore rules:** 13 extra tests in `firebase/rules-test` (run against the Firebase emulator, see HOW_TO_RUN.md).

## Summary

| Test class | Tests | What it covers | View |
| --- | --- | --- | --- |
| `order.OrderLifecycleTest` | 12 | every allowed and refused status change, end states, unknown status | white-box (every arrow) + black-box |
| `order.OrderBuilderTest` | 12 | line-count partitions, unavailable dish or deal, missing steps, field copying | black-box + boundaries |
| `bill.SplitStrategyTest` | 15 | the three strategies, the factory, rounding remainders, zero totals | partitions + boundaries |
| `cart.CartTest` | 20 | add / merge / cap, change quantity, remove, observers, read-only snapshot, **8-thread concurrency** | partitions + boundaries + white-box |
| `cart.CartStoreTest` | 6 | file round trip, replace, missing file, broken JSON, unwritable folder, old format | exceptions + I/O |
| `cart.CartAutoSaverTest` | 4 | background save, latest wins, shutdown, failing disk | concurrency |
| `cart.CartLineFactoryTest` | 4 | dish line with size, blank notes, deal line, `isDeal` | black-box |
| `report.SalesReportTest` | 9 | today / yesterday counts, sales, busiest hour, top 5, ratings | black-box + boundaries |
| `model.ModelTest` | 10 | helper methods on `Order`, `MenuItem`, `AppUser`, `DiningTable`, `CartLine` | black-box |
| `util.SpecificationTest` | 9 | preconditions and postconditions of `computeBill` and `computeRunningAverage` | exceptions + boundaries |
| `util.ContractTest` | 2 | `Contract.ensure` passes and fails | white-box |
| `util.BillCalculatorTest` *(existing)* | 10 | bill maths from the mockup | black-box |
| `util.PrepEstimatorTest` *(existing)* | 6 | ready-time estimate | black-box |
| `util.AllergenMapperTest` *(existing)* | 5 | allergen guessing | black-box |
| `util.FormatTest` *(existing)* | 4 | money and time formatting | black-box |
| **Total** | **128** | all passing | |

Test names follow `method_condition_expectedResult`. Every test asserts on a result, and no test depends on another test or on the order they run in (each one makes its own objects; files go in a JUnit `TemporaryFolder`).

## Input partitions and boundary values

| Method | Input | Valid partition | Invalid partition | Boundary values tested |
| --- | --- | --- | --- | --- |
| `Cart.add` | `line.qty` | 1 – 20 | ≤ 0, ≥ 21, `null` line | 0, 1, 20, 21 |
| `Cart.add` (merge) | existing + new qty | sum ≤ 20 | sum > 20 (capped, not an error) | 15 + 10 → 20 |
| `Cart.changeQty` | resulting qty | 1 – 20 | ≤ 0 (row removed), > 20 (stays 20) | 1 → 0, 20 → 21 |
| `Cart.changeQty` / `remove` | index | 0 … size−1 | −1, ≥ size (ignored) | −1, 5 on a 1-line cart |
| `OrderBuilder.build` | number of lines | 1 – 30 | 0, > 30 | 0, 1, 30, 31 |
| `OrderBuilder.build` | dish / deal | available / active | sold out / inactive | one bad line among good ones |
| `EqualSplit.split` | people | ≥ 1 | ≤ 0 (treated as 1) | −3, 0, 1, 3 |
| `EqualSplit.split` | total | ≥ 0 | (n/a) | 0, 1 (fewer rupees than people), 1000 (even), 1001 (remainder) |
| `ByPersonSplit.split` | members | 1 + | `null` / empty (falls back to whole) | 1 member, 3 equal members (remainder to last) |
| `computeBill` | `tipPercent` | ≥ 0 | < 0 | −1, 0 |
| `computeBill` | `customTipAmount` | −1 (use %), ≥ 0 | ≤ −2 | −2, −1, 0 |
| `computeRunningAverage` | `actualSeconds` | ≥ 1 | ≤ 0 | −5, 0, 1 |
| `OrderLifecycle.requireTransition` | (from, to) | the 7 arrows of the status flow | every other pair, `null` | each end state × every status |
| `SalesReport.build` | order time | today / yesterday / earlier | not saved yet (`createdAt == null`) | midnight today, 1 ms after |

## Black-box and white-box

- **Black-box (from the requirements):** the bill maths from the mockup, split rules, order limits and messages, dashboard numbers, cart behaviour as the guest sees it.
- **White-box (from the code):** `OrderLifecycleTest` covers every `canMoveTo` branch of every state. `CartTest` covers both sides of every `if` in `add`, `changeQty`, `remove` and `replaceAll` (JaCoCo branch coverage for `cart` is 82 % and for `order` 95 %). `CartStoreTest` covers the missing-file, broken-file and rename branches.

## Exceptions and specifications tested

- `OrderValidationException`: empty, too many lines, sold-out dish, inactive deal (exact messages checked).
- `IllegalOrderTransitionException`: illegal moves, `null` status; `getFrom()` and `getTo()` checked.
- `CartStorageException`: broken JSON, unwritable folder.
- `IllegalArgumentException` (preconditions): `computeBill`, `computeRunningAverage`, `Cart.add`.
- `IllegalStateException`: `OrderBuilder` with a skipped step; `Contract.ensure(false, …)`.

## Test-first evidence (Git)

The brief needs the Git history to show a failing test committed **before** the code that makes it pass, for at least three examples. That history has to come from your own commits. Suggested order, one pair of commits per item:

1. `test: add failing tests for order status transitions` (`OrderLifecycleTest`) → `feat: add OrderState / OrderLifecycle`
2. `test: add failing tests for bill split strategies` (`SplitStrategyTest`) → `refactor: replace split if-chain with SplitStrategy`
3. `test: add failing tests for OrderBuilder limits` (`OrderBuilderTest`) → `feat: build orders with OrderBuilder`
4. `test: add failing tests for cart file storage` (`CartStoreTest`) → `feat: save cart to cart.json`

List the commit hashes here once they are pushed:

| # | Test commit | Code commit |
| --- | --- | --- |
| 1 | | |
| 2 | | |
| 3 | | |
