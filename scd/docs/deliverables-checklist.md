# Deliverables checklist (all 18 items of the brief)

**Included** means the file is in this package. **Your step** means it needs something only you can do (push to GitHub, take screenshots, run the pipeline, present live).

| # | Deliverable | Phase | Location | Status |
| --- | --- | --- | --- | --- |
| 1 | Working source code | A | `core/`, `guest/`, `staff/` (`src/main/java`) | Included |
| 2 | Pattern documentation (3+ patterns, 6 used) | A | `docs/patterns.md` | Included |
| 3 | Specifications evidence (7 methods) | A | `docs/specifications.md` | Included |
| 4 | Error handling and logging note | A | `docs/error-handling.md` | Included |
| 5 | Concurrency description | A | `docs/concurrency.md` | Included |
| 6 | JUnit test suite (128 tests) | B | `core/src/test/java` | Included |
| 7 | Test plan with partitions and boundaries | B | `docs/test-plan.md` | Included. **Your step:** fill in the test-first commit hashes table |
| 8 | JaCoCo coverage report (93.6 %, target 70 %) | B | `docs/coverage/` (HTML, PDF, PNG, XML) | Included |
| 9 | Defect log (D-01 to D-11) | B | `docs/defects.md` | Included |
| 10 | Static analysis reports before and after | C | `docs/quality/before/`, `docs/quality/after/` | Included |
| 11 | Refactoring report with metrics | C | `docs/refactoring-report.md` | Included. **Your step:** make one commit per refactoring (suggested sequence is in the report) |
| 12 | CI workflow with green build | D | `.github/workflows/build.yml` | Workflow included. **Your step:** push and get a green run; put your `OWNER/REPO` in the README badge |
| 13 | Executable artifact | D | GitHub Release | **Your step:** build the APK (`./gradlew :guest:assembleDebug`), rename to `DineLink-1.0.0.apk`, attach it. The app is Android, so the APK replaces the `java -jar` file; tell your instructor |
| 14 | Tag v1.0.0, release notes, changelog | D | `CHANGELOG.md`, `docs/RELEASE_NOTES-v1.0.0.md` | Files included. **Your step:** branch `release/1.0.0`, tag, GitHub Release (commands in `docs/git-workflow.md`) |
| 15 | README, Javadoc, user guide | E | `README.md`, `docs/javadoc/index.html`, `docs/user-guide.md` | Included. **Your step:** fill the Team table in the README |
| 16 | Final report (8 to 10 pages) | E | `docs/final-report.pdf` (also `.docx` and `.md`) | Included. **Your step:** add team names, roll numbers and links on the first page |
| 17 | Demo (10 to 12 minutes) | E | `docs/demo-script.md` | Script included. **Your step:** rehearse and present live in Week 3 |
| 18 | Individual contribution evidence | All | Git history, pull requests, `docs/contribution-evidence.md` | Template included. **Your step:** each member fills in their own commits and reviews |

## Where the other files are

| File | Purpose |
| --- | --- |
| `docs/html/index.html` | Every Markdown document of the project rendered as HTML pages, for browsing without GitHub |
| `docs/javadoc/index.html` | Generated Javadoc for all 147 classes of `core`, `guest` and `staff` |
| `docs/viva-preparation.md` | Likely viva questions mapped to files |
| `docs/git-workflow.md` | Branches, pull requests, commit messages, release and tag commands |
| `docs/changed-files.md` | Files added or changed in the SE 321 refactor |
| `HOW_TO_RUN.md`, `VIVA_NOTES.md`, `DECISIONS.md` | Setup guide, Firebase study notes, design decisions |

## Rules that apply to every phase

- No direct pushes to `main`: feature branches and pull requests with a reviewer.
- Small, frequent commits with `feat:`, `fix:`, `test:`, `refactor:`, `docs:` prefixes.
- Every member must be able to explain everything they committed.
