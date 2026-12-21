# Shree Manjunath Provision Store (Shop Khata)

Offline-first Android credit ledger app for **Shree Manjunath Provision Store** (owner: **Yathesh Kumar BH**), built with **Kotlin**, **Jetpack Compose**, **Firebase Authentication (Google Sign-In)**, and **Cloud Firestore**.

## Features

- **Home ledger:** Total to collect, today's credit given and payments received, search, add customer, customer list sorted highest due first with `"No payment in 30 days"` tags, and bottom **Give credit** / **Receive payment** actions.
- **Give credit & Receive payment:** Fast number keypad, past-date picker for old notebook records, optional itemized grocery list with automatic totalling and recent-item chips, credit limit warnings, **Full due** shortcut, Cash/UPI toggle, and live `"Due after this"` preview.
- **Customer ledger page:** Due/advance balance, total taken/paid bar, Call & WhatsApp reminder (`wa.me/91...` with UPI ID), history newest first with running balance after each entry, **Edit** / **Cancel** (never deleted; cancelled entries remain struck through), and **Hide customer** when due is zero.
- **Menu:** 6-month credit vs. received bar chart, CSV backup download, shop settings (shop name and UPI ID), hidden customers, and Google sign-out.
- **Offline-first sync:** Stores money as whole paise (integers), uses Firestore persistent disk cache, updates customer totals in atomic `writeBatch` calls with `FieldValue.increment()` (no transactions), and displays **Waiting to sync** via `hasPendingWrites`.

## Project structure

- `app/` — Android Kotlin/Compose application (`com.example` namespace)
- `firestore.rules` — Zero-trust Firestore security rules scoped strictly to each authenticated user's `uid`
- `firebase-blueprint.json` — Firestore data model blueprint
- `firebase.json` — Single-database Firestore emulator configuration (port `8085`)
- `firestore.test.js` — Security rule unit tests using `@firebase/rules-unit-testing`
- `app/src/test/java/com/example/LedgerMathTest.kt` — Unit tests for ledger math, Indian rupee formatting, WhatsApp URLs, and CSV export

## How to clone and run

1. Clone the repository:
   ```bash
   git clone https://github.com/MadhanBV/CREDIT-LEDGER-MONITIZATIONS-APP-FOR-GROCERY-SHOPS.git
   ```
2. Open the folder in **Android Studio** (JDK 11+ / Gradle wrapper included).
3. **Firebase configuration:**
   - Replace `app/google-services.json` and `firestore_database_id` in `app/src/main/res/values/firebase_applet_config.xml` with your own Firebase project values if you are running a separate backend.
   - Enable **Google Sign-In** in Firebase Authentication and **Cloud Firestore**.
   - Register your machine's Android debug keystore **SHA-1** and **SHA-256** fingerprints in Firebase Project Settings so Google Sign-In works in local builds.
   - Deploy `firestore.rules` to your Firestore database.
4. Build and run on an Android phone or emulator:
   ```bash
   ./gradlew assembleDebug
   ```
   Or in Android Studio, click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

## Running tests

- **Android unit tests (ledger math):**
  ```bash
  ./gradlew :app:testDebugUnitTest --tests "com.example.LedgerMathTest"
  ```
- **Firestore security rule tests (requires Node.js and Firebase CLI):**
  ```bash
  firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"
  ```
