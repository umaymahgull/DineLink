# Viva preparation: where to find each answer

The brief says each student answers individual questions. Be ready to explain **your own** classes, tests and pull requests. This page maps each likely question to the file that holds the answer. Read the code before the viva; the notes are a map, not a script.

| Question in the brief | Where to look | One-line answer to be able to give |
| --- | --- | --- |
| Explain the classes and methods you wrote | `core/src/main/java/com/dinelink/core/...`, `docs/javadoc/index.html` | Start from the package map in `README.md`: model, data, order, bill, cart, report, exception, util. |
| The pattern you used and why | `docs/patterns.md` | Name the problem first (19 copies of the same listener code), then the pattern that removed it (Adapter). |
| One of your tests and what it proves | `docs/test-plan.md`, `core/src/test/java/...` | e.g. `CartTest.add_fromManyThreads_noLostUpdates`: 8 threads add 100 times, no update is lost, quantities stay capped at 20. |
| One of your pull requests | GitHub pull requests; `docs/contribution-evidence.md` | What changed, why, who reviewed it, what the tests showed. |
| How a precondition or invariant is checked | `docs/specifications.md`, `core/util/Contract.java` | Preconditions throw `IllegalArgumentException`; postconditions and invariants call `Contract.ensure`, which throws `IllegalStateException` and, unlike `assert`, also runs on a phone. |
| How the concurrent feature is thread-safe | `docs/concurrency.md`, `cart/Cart.java`, `cart/CartAutoSaver.java` | `synchronized` cart, deep read-only snapshots, one writer thread, `AtomicReference.getAndSet(null)` so the latest cart always wins, temp file then rename. |

## Other questions to expect

| Question | Answer and file |
| --- | --- |
| Why Android instead of Swing? | The design was approved as an Android app; MVC with Observer is met by Fragment = view, ViewModel = controller, Cart and repositories = model, LiveData and `CartListener` = observer. See the note in `docs/patterns.md`. |
| Why `Contract.ensure` and not `assert`? | Android does not enable assertions in an installed app (defect D-08 in `docs/defects.md`). |
| Which pattern is creational, structural, behavioral? | Builder and Factory (creational), Adapter (structural), Strategy, State and Observer (behavioral). |
| Why is coverage 93.6 % and not 100 %? | GUI classes and Firebase repositories are excluded (the brief allows excluding GUI); the 39 uncovered lines are listed in `docs/coverage/html/index.html`. Coverage only shows what is untested, not that the tests are good. |
| What did refactoring change, and how do you know? | `docs/refactoring-report.md`: before and after metrics (longest method 79 → 49 lines, duplicate blocks 8 → 5, 19 listener copies → 0), tests green after every step. |
| Name a smell that is still left. | A 15-parameter demo-data helper and two 45 to 49 line screen set-up methods; listed with reasons in the refactoring report. |
| What does the CI pipeline do? | `.github/workflows/build.yml`: tests, the 70 % coverage gate and the APK build on every push and pull request. |
| How do the phone and the server agree on order statuses? | `OrderLifecycle.requireTransition` on the phone and the same arrows in `firebase/firestore.rules`. |
| What is in the data file? | `cart.json`: a JSON array, one object per cart line (format in `README.md`). |
| How do Firestore listeners work? | `VIVA_NOTES.md` section 3: live listeners, one-time reads and writes. |

The longer study notes on the Firebase side are in `VIVA_NOTES.md`.
