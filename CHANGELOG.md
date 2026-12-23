# Changelog

All notable changes to DineLink. Versions follow [semantic versioning](https://semver.org) (MAJOR.MINOR.PATCH).

## [1.0.0] - 2026-12-19

First stable release for SE321.

### Added
- Design patterns: Builder (`OrderBuilder`), Factory (`CartLineFactory`, `SplitStrategies`), Adapter (`FirestoreListeners`), Strategy (bill split), State (order lifecycle), Observer (`Cart` → ViewModel and autosaver).
- Background cart autosave on its own thread (`CartAutoSaver`); the cart is now kept in `cart.json`. Carts saved by older versions are moved over once.
- Custom exceptions `OrderValidationException`, `IllegalOrderTransitionException`, `CartStorageException`.
- Preconditions, postconditions and invariants (`Contract.ensure`) in `BillCalculator`, `PrepEstimator`, `Cart` and `OrderBuilder`.
- `SalesReport`: owner dashboard numbers worked out with Java streams.
- 103 new unit tests (128 in total), JaCoCo core-logic coverage report, and a 70 % coverage gate.
- GitHub Actions CI (`.github/workflows/build.yml`): tests, coverage gate and APK on every push and pull request.
- Documentation in `docs/`.

### Changed
- Logging uses `java.util.logging` everywhere instead of `android.util.Log`.
- Waiter and kitchen status buttons check the order's state first; a stale tap shows "This order has already moved on" instead of a generic error.
- Long methods split up (`DemoDataSeeder.seed`, `DealsFragment.edit`, `MenuItemEditFragment.save`, `DashboardFragment.renderNumbers`, `GuestViewModel.placeOrder`).
- Duplicated UI code moved into `OrderCardActions`, `OwnerListHeader` and `StaffSession.showAccountMenu`.
- Best-seller ties on the dashboard are sorted by name, so the list no longer changes order between refreshes.

### Fixed
- Exceptions that were silently swallowed (cart save and load, TheMealDB parsing, install referrer, QR drawing) are now handled and logged. See `docs/defects.md`.

### Known issues
- Notifications only arrive while the app is open (no server push on the free Firebase plan).
- AI features (menu assistant, voice ordering, review insights) and menu translation are future scope.

### How to run
Install `DineLink-1.0.0.apk` on an Android 7.0+ phone (`adb install DineLink-1.0.0.apk`, or open the file on the phone and allow installing from this source). To build it yourself, see README.md.

### Release verification checklist

Before publishing a release, verify:

- [ ] Android APK builds successfully.
- [ ] Automated unit tests pass.
- [ ] JaCoCo coverage meets the configured threshold.
- [ ] Release notes and version number are reviewed.
- [ ] Git tag matches the release version.
- [ ] APK is attached to the GitHub Release.
