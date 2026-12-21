# How to run DineLink in Android Studio

DineLink is **one app**. On the Welcome screen people choose **Continue as guest**, **Customer sign in** or **Staff sign in**. It is built from three Gradle modules:

| Module | Run configuration | Package | Who uses it |
| --- | --- | --- | --- |
| `guest` (**DineLink**) | `guest` (the only one you run) | `com.dinelink.guest` | Everyone: guests, customers, staff |
| `staff` (library) | none | `com.dinelink.staff` | Waiter, kitchen and owner screens, packaged into the app |
| `core` (library) | none | `com.dinelink.core` | Shared code |

The app talks to the same free Firebase project (Spark plan, no credit card).
Plan about 45 minutes for the first setup. After that, running the apps takes one click.

---

## 1. Install the tools

1. Install the latest stable **Android Studio** from <https://developer.android.com/studio>.
   It already contains Java (JDK 21), so you do not need to install Java separately.
2. Open Android Studio once and finish the setup wizard (choose *Standard*).
3. Open **Tools > SDK Manager**:
   - **SDK Platforms** tab: tick **Android 16 (API 36)**.
   - **SDK Tools** tab: make sure **Android SDK Build-Tools**, **Android Emulator** and
     **Android SDK Platform-Tools** are ticked.
   - Click **Apply** and wait for the downloads.

## 2. Open the project

1. Unzip `DineLink.zip` somewhere simple, for example `C:\Projects\DineLink` or `~/Projects/DineLink`
   (avoid paths with spaces or non-English letters).
2. Android Studio: **File > Open** and pick the `DineLink` folder (the one that contains `settings.gradle`).
3. Click **Trust Project** if asked.
4. Android Studio starts a **Gradle sync** by itself (bottom status bar). The first sync downloads
   libraries and can take 5 to 10 minutes. Wait until it says *Gradle sync finished*.
   - If it asks to use the **Gradle wrapper**, say yes.
   - If the **AGP Upgrade Assistant** pops up, you can click *Remind me later*. The project builds as it is.

> The project ships with a `google-services.json` in **both** `guest/` and `staff/` (the same file, because one Firebase project has both apps). Replace it as in step 3.
> The apps will compile, but they cannot talk to Firebase until you replace it in step 3.

## 3. Create your Firebase project (one time)

1. Go to <https://console.firebase.google.com> and click **Create a project**.
   Name it e.g. `dinelink-demo`. Skip Google Analytics. Stay on the free **Spark** plan.
2. **Add one Android app** (the Android icon on the project overview):
   - Package name `com.dinelink.guest`, nickname "DineLink". (No second app is needed any more.)
   - Add the **SHA-1** of your debug key (needed for Google sign-in):
     in Android Studio open the **Gradle** panel (right side) > `DineLink` > `guest` > *Tasks* > *android* >
     double-click **signingReport**, then copy the `SHA1:` line of the `debug` variant.
     (If you don't see the task list, enable *Settings > Experimental > Configure all Gradle tasks during sync*,
     or run `./gradlew :guest:signingReport` in the Terminal tab.) The same SHA-1 works for all screens, since it is one app.
3. Download **google-services.json** and **replace** `guest/google-services.json` with it. (`staff/google-services.json` no longer exists.)
4. **Authentication > Get started > Sign-in method**, enable:
   - **Anonymous** (guests are signed in silently)
   - **Email/Password** (staff accounts)
   - **Google** (optional "keep my history" for guests). Open the Google provider again and copy the
     **Web client ID** (looks like `1234-abc.apps.googleusercontent.com`).
     Paste it into `guest/build.gradle` as the value of `WEB_CLIENT_ID`.
5. **Firestore Database > Create database** > *Start in production mode* > choose the region
   nearest to you (it cannot be changed later).
6. **Firestore rules**: open the *Rules* tab, delete everything, paste the whole content of
   `firebase/firestore.rules`, click **Publish**.
   *(Or with the Firebase CLI, see step 10.)*
7. *(No AI setup is needed: the AI features are future scope and not part of this version.)*
8. **Hosting address**: in `gradle.properties` set `hostingHost` to your project's address,
   e.g. `dinelink-demo.web.app` (Firebase console > Hosting shows it). This one value is used by
   both apps: it is the address printed inside every table QR code (staff) and the App Link
   the guest app opens (guest).
9. In Android Studio click **File > Sync Project with Gradle Files** after editing a `build.gradle` or `gradle.properties` file.

## 4. Create the emulator (or use your phone)

**Emulator:** *Tools > Device Manager > + > Create Virtual Device* > pick **Pixel 8** >
pick a system image **with Google Play** (API 35 or 36) > Finish. Google Play images are needed
for the QR scanner and Google sign-in.

**Real phone (recommended for the QR code):** *Settings > About phone* > tap *Build number* 7 times,
then *Developer options > USB debugging* on. Plug it in and allow the computer.

## 5. Make yourself the owner

1. In the toolbar, pick the **guest** run configuration (the drop-down left of the green button).
2. Click the green **Run** button. On the Welcome screen tap **Staff sign in**.
3. Tap **Create staff account**, enter your name, email and a password (8+ characters).
   You now see "Waiting for the owner".
4. **Owner bootstrap (only once):** in the Firebase console open **Firestore Database > Data > users**,
   click your document, and change the field `role` from `pending` to `owner`.
   The app moves to the owner screens by itself within a second.
5. In the owner app open the menu (three lines, top left) > **Settings** > **Load demo data**.
   This creates the "Dera Kitchen" restaurant: 6 categories, 15 dishes with photos, 12 tables and 3 deals.

## 6. Run the guest app

1. In the toolbar, pick the **guest** run configuration > **Run**.
2. On "Find your table", type **4** and tap *Continue* (or scan a printed QR, step 8).
3. The table is still closed. In the **staff** app (keep both installed), go to **Waiter view** >
   tap **Table 4** > *Open table*. Note the 4-digit PIN.
4. Back in the guest app enter your name and the PIN, tap **Join table** and order.

Tip: install both apps on the same emulator. Switch between them with the recent-apps button.

## 7. A full demo, step by step

| # | Where | What to do | What you should see |
|---|---|---|---|
| 1 | Staff (owner) | Settings > Load demo data | Toast "Demo data loaded" |
| 2 | Staff > Waiter view | Tap Table 4 > Open table | Tile turns green, PIN shown |
| 3 | Guest | Type table 4, enter name + PIN, Join | Menu with categories and deals |
| 4 | Guest | Tap Chicken Karahi > Half > Add to cart > Cart > Place order | Order shows *Pending* in Orders |
| 5 | Staff > Waiter > Orders | Accept | Guest sees *Accepted* and "~18 min" |
| 6 | Staff > Kitchen view | Start cooking, then Mark ready | Guest gets "ready" notification; waiter gets one too |
| 7 | Staff > Waiter > Table 4 | Mark served | Guest stepper reaches *Served* |
| 8 | Guest | Call waiter > Water | Waiter Calls tab shows it with a timer (red after 3 min) |
| 9 | Guest | Menu > tap the "Family karahi" deal card | Deal details: dishes, price, "You save", Add to cart |
| 10 | Guest | Bill > tip 10% > Split equally > Cash > Request payment | Table tile turns amber |
| 11 | Staff > Waiter > Table 4 > Bill | Confirm payment | Guest sees receipt + rating dialog |
| 12 | Staff (owner) > Dashboard | Open it | Orders today, sales, busiest hour, best sellers, rating |

## 8. Table QR codes (optional, for the real "scan at the table" flow)

1. Owner > **Tables** > **QR codes** > **Print all** (or "Save as PDF" in the print screen).
2. Each code opens `https://<your-project>.web.app/t/T04`.
3. That link must be served by **Firebase Hosting**, see step 10. Until the guest app is on Google Play,
   set `USE_APK = true` in `firebase/hosting/public/t/index.html` and put your APK in
   `firebase/hosting/public/apk/dinelink-guest.apk` (step 11).
4. Inside the guest app you can always use **Scan table QR** or type the number, so QR hosting is not
   needed for a class demo.

## 9. Run the unit tests

In the Project panel right-click `core/src/test/java` > **Run 'Tests in java'**.
25 tests check the bill maths, prep-time estimate, allergen guessing and formatting.
The tests live in the `core` module because that is where the logic they test lives.

## 10. Firebase CLI (optional: rules, indexes and hosting from the terminal)

```bash
npm install -g firebase-tools
firebase login
cd firebase
firebase use --add            # pick your project
firebase deploy --only firestore:rules,firestore:indexes,hosting
```

Rules tests against the local emulator (spec Section 16):

```bash
cd firebase/rules-test
npm install
npm test
```

## 11. Build an APK to hand out

*Build > Generate App Bundles or APKs > Generate APKs* and pick the module you want (`guest` or `staff`).
The file appears under `guest/build/outputs/apk/` or `staff/build/outputs/apk/`. Release builds are signed with the debug key
so they install anywhere for a demo; use your own key before publishing to Google Play.
For App Links, put the SHA-256 of the signing key into `firebase/hosting/public/.well-known/assetlinks.json`.

---

## Troubleshooting

| Problem | Fix |
|---|---|
| Sync fails with *"SDK location not found"* | *File > Project Structure > SDK Location*, choose the Android SDK folder (Android Studio fills `local.properties`). |
| Sync says *compileSdk 36 not installed* | Step 1.3, install Android 16 (API 36). |
| *"No matching client found for package name"* | `google-services.json` is the placeholder or from another project. Download it again (step 3.3) after adding **both** package names. |
| Guest app stuck on "Opening your table" | Anonymous sign-in is not enabled (step 3.4), or no internet on the emulator. |
| "Wrong PIN" although it is right | The waiter re-opened the table and got a new PIN. Check Waiter > table > Session. |
| Lists stay empty, Logcat shows `PERMISSION_DENIED` | Rules not published (step 3.6), or your user is still `pending`. |
| Staff account stays on "Waiting for the owner" | Set `role` to `owner` (first account) or approve it in Owner > Staff. |
| Google sign-in: "No credentials available" | Add the debug SHA-1 (step 3.2), paste the Web client ID (step 3.4), use an emulator image **with Google Play** and sign in to a Google account on it. |
| Scanner button does nothing | The emulator image has no Google Play, or Play services are still updating. Type the table number instead. |
| `Execution failed for task ':guest:processDebugGoogleServices'` (or `:staff:`) | `google-services.json` must sit directly in the `guest/` and in the `staff/` folder. |
| Android Studio wants a newer AGP / Gradle | Optional. The wrapper (Gradle 8.14.3, AGP 8.12) works with current Android Studio. |

## Project map (where to look)

```
core/    shared Android library: models, Firebase repositories (core/data), bill/prep logic, theme, icons
         core/src/test/  unit tests
guest/   the app (WelcomeActivity -> EntryActivity -> GuestMainActivity, CustomerAuthActivity)
staff/   library with the staff screens (StaffLaunchActivity -> Waiter / Kitchen / Owner), packaged inside the guest app
firebase/        firestore.rules, indexes, hosting page, rules tests
DECISIONS.md     every choice made where the spec left room
```


## Republish the Firestore rules after the one-app change

The one-app version adds a `customer` (member) role. Open **Firestore Database > Rules**, paste the
new contents of `firebase/firestore.rules` and click **Publish**. Without this, "Create membership" is refused.
Uninstall the old DineLink and DineLink Staff apps before installing this one.
