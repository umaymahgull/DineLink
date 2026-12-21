# Git workflow and release commands

## Branches and pull requests

```bash
git checkout -b feature/order-builder          # one branch per feature or refactoring
git add -p                                      # review what you stage
git commit -m "feat: build orders with OrderBuilder"
git push -u origin feature/order-builder
# open a pull request on GitHub, ask a teammate to review, merge when CI is green
```

`main` accepts changes only through pull requests. Use these message prefixes: `feat:`, `fix:`, `test:`, `refactor:`, `docs:`.

## Test-first pair (repeat at least three times)

```bash
# 1. failing test first
git commit -am "test: add failing tests for order status transitions"
# 2. minimum code to pass
git commit -am "feat: add OrderState and OrderLifecycle"
# 3. refactor while green
git commit -am "refactor: simplify transition table"
git log --oneline          # copy the two hashes into the table in docs/test-plan.md
```

## One commit per refactoring

Use the sequence at the end of `docs/refactoring-report.md` (for example `refactor: extract FirestoreListeners adapter from repositories`). Run `./gradlew :core:testDebugUnitTest` before each commit.

## Release

```bash
git checkout main && git pull
git checkout -b release/1.0.0                   # bug fixes only from now on
git push -u origin release/1.0.0

./gradlew :core:testDebugUnitTest :core:jacocoCoreLogicCheck :guest:assembleDebug
cp guest/build/outputs/apk/debug/guest-debug.apk DineLink-1.0.0.apk

git tag -a v1.0.0 -m "First stable release"
git push origin v1.0.0
```

On GitHub: **Releases → Draft a new release**, choose tag `v1.0.0`, paste `docs/RELEASE_NOTES-v1.0.0.md`, attach `DineLink-1.0.0.apk` and publish. Install the APK on a second phone before submitting, to prove it runs on another device.

## README badge

In `README.md` replace `OWNER/REPO` in the badge line with your GitHub user and repository name, for example `https://github.com/your-user/DineLink/actions/workflows/build.yml/badge.svg`.
