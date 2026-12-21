# Demo script (10 to 12 minutes)

Run the demo on one emulator or two phones: one signed in as **owner**, one as **guest**. Do the setup in `HOW_TO_RUN.md` first (Firebase project, owner role, **Settings → Load demo data**). Rehearse once with a timer.

| Time | What to show | What to say |
| --- | --- | --- |
| 0:00 – 1:00 | Slide or README: the problem, three modules (`core`, `guest`, `staff`) | Guests order from the table QR; staff see everything live. Logic lives in `core`, screens only display. |
| 1:00 – 2:00 | Owner: **Settings → Load demo data**, then Menu and Tables screens | The owner manages menu, tables, deals and QR codes. |
| 2:00 – 3:00 | Waiter: floor map, tap **Table 4 → Open table** | The tile turns green and the table PIN appears. |
| 3:00 – 4:30 | Guest: join table 4 with name and PIN, open a dish, choose size, **Add to cart**, close and reopen the app | The cart is saved by a background thread in `cart.json`. This is the concurrent feature. |
| 4:30 – 5:30 | Guest: **Place order** | `OrderBuilder` checks the order. Show a sold-out dish being refused with a clear message (Builder and `OrderValidationException`). |
| 5:30 – 7:00 | Waiter **Accept**, Kitchen **Start** and **Ready**, waiter **Mark served**, watch the guest stepper | State pattern: each status knows its next statuses. Tap a stale button to show "This order has already moved on". |
| 7:00 – 7:45 | Guest: **Call waiter → Water**, waiter Calls tab | Live calls with a timer. |
| 7:45 – 9:00 | Guest: **Bill**, tip 10 %, **Split equally**, **Request payment**; waiter **Confirm payment**; rating dialog | Strategy pattern: the split classes always add up exactly to the total. |
| 9:00 – 9:45 | Owner **Dashboard** | Numbers come from `SalesReport`, written with streams and unit tested. |
| 9:45 – 11:00 | Android Studio: run `./gradlew :core:testDebugUnitTest`, open `docs/coverage/html/index.html` | 128 tests, 93.6 % core-logic line coverage. |
| 11:00 – 12:00 | GitHub: green Actions run, Release page with the APK, `CHANGELOG.md` | CI runs the tests and the 70 % gate on every push. |

**Backup plan.** If the network fails, show the unit tests, the coverage report and the Javadoc (`docs/javadoc/index.html`) from the local folder, and describe the live flow from `docs/user-guide.md`.

**Checklist before the demo:** phones charged, notifications allowed on both, demo data loaded, Table 4 closed (so you can open it live), APK installed on a second phone, Actions run is green, release tag visible.
