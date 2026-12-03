# RoomEase

RoomEase is a native Android app (Kotlin, Jetpack Compose, Material 3) that helps roommates share chores, split expenses (with on-device receipt scanning), and message each other. It is a pair project for CS 4720, Fall 2026.

## Submission images — file paths

This README is at the **repository root: `README.md`**. All four images are committed to the repository at these exact paths, relative to the repository root:

| Image | Repository file path |
|---|---|
| Complete Firebase security rules | [`docs/assets/diagrams/RoomEase-Firebase-Security-Rules.png`](docs/assets/diagrams/RoomEase-Firebase-Security-Rules.png) |
| Firestore rules | [`docs/assets/diagrams/RoomEase-Firestore-Rules.png`](docs/assets/diagrams/RoomEase-Firestore-Rules.png) |
| Storage rules | [`docs/assets/diagrams/RoomEase-Storage-Rules.png`](docs/assets/diagrams/RoomEase-Storage-Rules.png) |
| Architecture and security overview | [`docs/assets/diagrams/RoomEase-Architecture-and-Security-Diagram.png`](docs/assets/diagrams/RoomEase-Architecture-and-Security-Diagram.png) |

The rule images are accurate source renderings, not Firebase Console screenshots. The overview is the final AI-generated summary diagram.

## Install the app (professor / evaluator)

The APK is **distributed privately** through the course submission or a restricted file-sharing link supplied directly to the professor. It is not published as a public GitHub Release, and the public project webpage does not contain an APK download link.

1. Download the supplied `RoomEase-v1.0.0.apk` on an **Android 8.0+** phone or tablet.
2. Open the APK and, if prompted, allow installation from the browser or file manager used to download it.
3. Open **RoomEase** with an internet connection. Create an email/password account or choose **Continue with Google**. Google sign-in requires compatible Google Play services.
4. Choose **Create household** to explore independently. To test shared chores/chat, create a second account on another device and join with the invite code; the first account approves the request in Settings. Joining an existing team household requires its owner's approval.

The supplied APK includes the live Firebase configuration. **No Android Studio, local Firebase emulators, USB connection, developer credentials, or `google-services.json` download is needed to run it.** It is a debug-signed class-project build, not a Play Store release.

If an earlier RoomEase build uses a different teammate's signing key, Android may refuse to update it. Uninstall the earlier build before installing this APK. Uninstalling removes local drafts, settings, and receipt photos that were never uploaded; synced household data remains in Firebase.

### Submission links and team

- [Pitch slides](https://docs.google.com/presentation/d/1qo03UOovuM3Z9-Uvk242wLxh_rWuSTiIngM0jX1CJ8Q/edit?usp=sharing)
- [Public project webpage](https://raheelasyed.github.io/RoomEase/) — live on GitHub Pages from `main` → `/docs`. Source: [docs/index.html](docs/index.html).
- Team: **Alif Khokhar and Raheel Syed**. Contributions are listed below and on the project webpage.
- Final screenshots: **Raheel is adding screenshots from the actual app**. No mockup is presented as a real screenshot.
- Supporting submission diagrams: [complete security rules](docs/assets/diagrams/RoomEase-Firebase-Security-Rules.png), [Firestore rules](docs/assets/diagrams/RoomEase-Firestore-Rules.png), [Storage rules](docs/assets/diagrams/RoomEase-Storage-Rules.png), and [architecture/security overview](docs/assets/diagrams/RoomEase-Architecture-and-Security-Diagram.png). These are diagrams/source renderings, not app or Firebase Console screenshots.
- Private APK delivery and professor access to the pitch slides: **completed, confirmed by the team on December 3, 2026**.

| Team member | Contributions |
|---|---|
| Ali (Alif Khokhar) | Expenses Functionality; Receipt & Bill Scanning; In-App Messaging; User Settings; Firebase & Security; Testing & Integration |
| Raheel Syed | Authentication & Accounts; Create & Join Households; Chores Functionality; Home Dashboard; UI, Navigation, & Polish; Testing & Integration |

### Show & Tell 1 update

Show & Tell 1 went well, we discussed current features as well as future features. Notably, we discussed the receipt scanning feature and ways to ensure local AI or OCR scanning capabilities work on a variety of devices.

### Current verification status

| Check | Status |
|---|---|
| Live-config debug APK, valid signature, emulator mode off | Verified |
| Kotlin unit tests | 31 passed |
| Firestore, Storage, and upload-abuse security tests | 60 passed |
| Android lint | 0 errors; 6 dependency update warnings |
| Deployed Firebase Auth / Firestore / Storage configuration and rules | Configured; deployed rules compared with tested files |
| Live unauthenticated receipt upload | Denied (HTTP 403) |
| Google account-picker sign-in | Complete — team-confirmed December 3, 2026 |
| Camera capture, OCR, receipt upload and viewing | Complete — team-confirmed December 3, 2026 |
| Microphone dictation with real speech | Complete — team-confirmed December 3, 2026 |
| Settings persistence and interruption recovery | Complete — team-confirmed December 3, 2026 |

Device acceptance results above were confirmed by the team; they are distinct from the automated checks run during development. [The manual test plan](docs/MANUAL_TEST_PLAN.md) remains available for repeat testing.

**Stack:** Kotlin · Jetpack Compose + Material 3 · Navigation Compose (single Activity) · ViewModel + StateFlow + SavedStateHandle · Firebase Auth (email/password + Google through Credential Manager) · Cloud Firestore · Preferences DataStore · CameraX · ML Kit on-device text recognition · Android SpeechRecognizer.

The design follows the Figma *Mockups v2 (Android)* page: brand green `#1E7D5A` / blue `#1D72A2`, a light grey canvas, white rounded cards, initials avatars and pill buttons.

---

## 1. Setup

### Requirements
- Android Studio (2026.x) with Android SDK 37. The project targets SDK 37 and requires at least SDK 26.
- Firebase Auth and Firestore work on **Spark**. Optional receipt uploads use Cloud Storage, which requires **Blaze** for a live project. Local emulator uploads need no billing. No Cloud Functions are used. See [receipt upload and Google sign-in setup](docs/UPLOAD_AND_GOOGLE_SETUP.md). Blaze is turned on for the live project on purpose, for receipt uploads.

### Firebase console (one time)
1. **Register the Android app** with package `edu.virginia.cs4720.roomease`.
2. **Authentication → Sign-in method:**
   - Enable **Email/Password**.
   - Enable **Google** and set a support email.
3. **Add your signing fingerprint.** Google sign-in needs it.
   - Print the debug key's SHA-1:
     ```bash
     ./gradlew signingReport
     ```
     The same value is shown by:
     ```bash
     keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android
     ```
   - In **Project settings → Your apps → Add fingerprint**, paste the SHA-1 (and the SHA-256).
   - Add every machine's debug key and any release key the same way.
4. **Download `google-services.json` again** after enabling Google sign-in, and put it in `app/`.
   - The new file contains the OAuth web client ID that the build turns into `R.string.default_web_client_id`.
   - The app looks this ID up at runtime. Until it exists, "Continue with Google" shows a "not set up yet" message instead of crashing.
   - `google-services.json` is git-ignored because this repo is public.
5. **Firestore Database:** create it in *production mode*.
6. **Publish the security rules**, either:
   - by pasting `firestore.rules` into **Firestore → Rules → Publish**, or
   - from the CLI:
     ```bash
     npx firebase-tools deploy --only firestore:rules,firestore:indexes --project <your-project-id>
     ```
   - ⚠️ Until the rules are published, production mode denies every request and the app can't load anything.

### Run
Open the project in Android Studio and press **Run**, or:
```bash
./gradlew installDebug
```

### Run against the local Firebase Emulator Suite (no live data)
```bash
cd firestore-tests && npm install && cd ..
```
```bash
./firestore-tests/node_modules/.bin/firebase emulators:start --only auth,firestore,storage --project demo-roomease
```
```bash
./gradlew installDebug -Proomease.useEmulator=true
```
```bash
adb reverse tcp:9099 tcp:9099 && adb reverse tcp:8080 tcp:8080 && adb reverse tcp:9199 tcp:9199
```
Debug builds with `-Proomease.useEmulator=true` select the public `config/emulator/firebase-demo.json` and connect to `127.0.0.1:9099` (Auth), `:8080` (Firestore), and `:9199` (Storage). `adb reverse` forwards those ports from the device to your computer. On PowerShell quote the property: `./gradlew.bat installDebug '-Proomease.useEmulator=true'`. This demo configuration cannot verify real Google account sign-in. Normal builds still require your real `app/google-services.json`. Release builds never enable the emulator flag.

We don't use `10.0.2.2` because Android 17 (API 37) blocks apps from reaching local-network addresses without an extra permission. Loopback through `adb reverse` works on both emulators and USB-connected phones. Plain-HTTP (cleartext) access to the emulator is allowed **only in debug builds** (`app/src/debug/res/xml/network_security_config.xml`).

---

## 2. Architecture (and where each lecture shows up)

```
UI (Compose screens, stateless + wrapper "Route" composables)        L4, L6, L8
  └─ ViewModel per screen: one immutable UiState in a StateFlow,      L6, L9
     SavedStateHandle for restorable form values
      └─ Repositories (Auth, Household, Chore, Expense, Chat, Settings) L9
          └─ Firestore snapshot listeners → Flow (callbackFlow)        L12
             DataStore (settings, chat drafts)                         L9
             App-private files (receipt photos)                        L17
```
- **Wiring:** dependencies are wired by hand in `AppContainer`, which `RoomEaseApp` builds once (L9 "Wiring it up"). There's no Hilt.
- **Navigation:** a single Activity with Navigation Compose and string routes (L7 Model B).
  - Session state picks the graph: Login → Onboarding → Main. This is L11 "auth state drives navigation".
  - The main graph has four tabs: **Chores, Expenses, Chat, Settings**.
- **Data flow:** one direction only. State flows down; events flow up as lambdas (L6). Every screen has a `@Preview`, including one at `fontScale = 1.5f` (L8).
- **Layout of the code:**
  - `data/`: repositories and Firestore mapping
  - `domain/`: pure Kotlin (split math, receipt parser, validation), covered by unit tests
  - `ui/`: screens and ViewModels

### Design decisions that differ from the mockups
- **Tabs:** the Figma bottom bar is Home/Social/Money/Chores/Docs. The project requires four distinct signed-in screens, so the app uses **Chores / Expenses / Chat / Settings** in the same visual style.
- **Optional receipt uploads:** photos start in app-private storage. After saving, the payer can expand the ledger entry and tap **Upload receipt**. Current household members can view the uploaded image. Avatars still use initials.
- **Upload abuse limits:** 1,000 reservations for the project lifetime, 20 per account per rolling 24 hours, at least 60 seconds apart, and immutable JPEG files up to 2 MiB. These are enforced by rules, not only the UI. See [upload safety](docs/UPLOAD_SAFETY.md) for required initialization and limits of billing protection.
- **No chore-swap feature:** there was no existing chore-swap implementation to keep, so none was added.

---

## 3. Firestore data model, queries and permissions

Everything is denied by default. Every collection below has explicit rules in `firestore.rules`, and the tests in `firestore-tests/` cover them.

| Collection | Fields | Queries the app runs | Who can do what |
|---|---|---|---|
| `users/{uid}` | `uid, displayName, email, householdId, pendingHouseholdId, createdAt` | Listen to own doc | Only the owner can read or write it. `householdId` is **navigation state only**. It can only go from `null` to a household where the account is a member *after the same batch*, or back to `null` once the account has been removed. Access to household data is always checked against `members/{uid}`. |
| `inviteCodes/{code}` | `householdId, householdName, ownerId, createdAt` | `get` by typed code | Any signed-in user can `get` one code; listing is denied. The owner creates it in the household-creation batch. It can never be overwritten. |
| `households/{hid}` | `name, ownerId, inviteCode, createdAt` | Listen to doc | Members can read. It's created atomically with the owner's member doc and its invite code. Only the owner can rename it; `ownerId` is immutable. |
| `households/{hid}/members/{uid}` | `uid, displayName, role (owner\|member), joinedAt` | Listen to own doc (routing); list the roster | The **membership authority**. You can always `get` your own doc; members can list the roster. Create is allowed **only** for the founding owner in the creation batch, or for a joiner whose `joinRequests/{uid}` the owner has **approved**. Either way the account must have had no household before. No updates. **Only the owner can delete (remove) a member**, never themselves or another owner. |
| `households/{hid}/joinRequests/{uid}` | `uid, displayName, email, code, status, createdAt, decidedBy, decidedAt` | Owner: `where status == pending`; joiner: listen to own doc | The joiner creates their own request with `status: pending` and the household's real code. Only the owner can change the status (once) to `approved` or `declined`. The joiner can withdraw. |
| `households/{hid}/chores/{id}` | `title, assigneeId, assigneeName, createdBy, createdByName, dueDate, done, completedAt, repeat (none\|daily\|weekly\|biweekly\|monthly), rotate, lastCompletedBy, lastCompletedAt, createdAt` | `orderBy dueDate` (live) | Members read. A member creates with `createdBy` = themselves and an assignee who is a member. **Only the assignee** can tick a one-off chore (`done`/`completedAt`). **Only the assignee** can complete a *repeating* chore, which moves it on in place: a later `dueDate`, the next member if it rotates, and `lastCompletedBy` = themselves at server time. Only that same person can undo it. Any member can **edit** title, assignee (must be a member), due date, repeat and rotate. `createdBy` and completion fields can't be edited. The creator or owner can delete. |
| `households/{hid}/expenses/{id}` | `description, merchant, totalCents (int), paidBy, paidByName, participantIds (1–8 members, unique), hasReceipt, createdAt, receiptUploaded (optional; defaults false)` | `orderBy createdAt desc limit 200` (live) | Members read. The payer must be the writer, participants must be current members, and cents must be a positive integer. Financial fields are immutable. Only the payer may change receiptUploaded from false to true for an expense with a receipt. Image bytes stay out of Firestore. |
| `households/{hid}/messages/{id}` | `text (1–1000), senderId, senderName, createdAt` | `orderBy createdAt limitToLast 200` (live) | Members read. `senderId` must equal the writer (no forged senders), and `createdAt` must be the server time. No edits or deletes. |

**Indexes:** every query uses a single field, so `firestore.indexes.json` is empty and kept for deploys.

### Onboarding without Cloud Functions (owner-approved invites)
1. **Owner creates the household.** One client batch writes the household, the owner's member doc, `inviteCodes/{code}`, and `users/{uid}.householdId`. The rules check each piece against the others (`getAfter` / `existsAfter`).
2. **Joiner enters the code.** The app reads `inviteCodes/{code}` and creates `joinRequests/{joinerUid}`.
3. **Owner approves** in **Settings → Join requests**. The request's document ID is the joiner's UID, so the approval is tied to that one account.
4. **Joiner's app finishes the join.** It sees the approval and writes `members/{uid}` + `users/{uid}.householdId` in one batch. The rules allow that only when the request is `approved`.

Guessing a household ID, or even knowing the code, never grants membership.

### Simplifications made to stay enforceable on Spark
- **Shares aren't stored.** Each person's share is derived from `totalCents` + `participantIds` with a deterministic split: `total / n` each, and the leftover cents go one each to participants in sorted-UID order. Rules can't loop over a map to check a sum, so storing only these two fields means the stored data can't be internally inconsistent.
- **At most 8 participants per expense** (and the app caps households at 8). Rules check each participant's membership individually, and Firestore limits how many documents one write's rules can look up.
- **Owners can remove members; members can't leave on their own; expenses can't be edited.** A removed account's app clears its stale `householdId`; the rules allow that only once its membership doc is gone. It can then join or create a household again.
- **Repeating chores are scheduled by the app, not a server.** When the assignee ticks one, their app moves the same chore on: one interval later and never in the past, to the next member in name order if it rotates. It isn't greyed out, and a snackbar offers Undo. The rules ensure only the assignee can do this, the date only moves forward, the new assignee is a member, and the completer is recorded truthfully. They can't check the date math itself, which is covered by unit tests.
- **Weekly progress (Sun–Sat):** counts one-off chores completed this week and repeating chores last completed this week, out of those plus the open chores due this week (or overdue). Below it: this week's chores, then **Upcoming**, then **Completed**. Completed only lists chores completed this week, including repeating chores, which show there as well as under their next due date. It clears when the next week starts.

---

## 4. Lifecycle, offline and duplicate protection

- **What survives rotation and process death:**
  - The current tab and screen (saved NavController back stack)
  - Chore filter, expanded expense, every form field, the chat draft, the receipt preview, and the scan result (`SavedStateHandle`)
  - Passwords are kept in ViewModel memory only, never written to saved state.
- **What survives a full app restart:** the chat draft (DataStore) and the receipt photo (`filesDir/receipts/pending_<expenseId>.jpg`).
- **Camera:** bound to the screen lifecycle with `bindToLifecycle`, so it's released on stop (incoming call, home button) and unbound when you leave the screen.
- **Microphone:** `SpeechRecognizer` is cancelled and destroyed on `ON_PAUSE` and on leaving the screen.
- **No duplicate saves:** new chores and expenses get a document ID once, stored in saved state.
  - A retry or rotation reuses the same ID.
  - The app checks the local cache before writing.
  - Buttons are disabled while saving.
- **No duplicate sends:** chat clears the draft before queuing the write, and Firestore's offline queue retries delivery on its own.
- **Pending sync:** listeners use `MetadataChanges.INCLUDE`.
  - Unconfirmed writes show **"Pending sync"** (chores, expenses) or **"Sending…"** (chat).
  - If the server rejects a queued write, a snackbar explains why.
- **Receipt privacy:** local photos are excluded from cloud backup and device transfer (`backup_rules.xml`, `data_extraction_rules.xml`). Explicit uploads go to `households/{hid}/expenses/{id}/receipt.jpg` in Storage; `storage.rules` checks membership against Firestore. The payer uploads, current members read, and published files cannot be overwritten or deleted by clients. Uploads strip EXIF metadata. The app uses authenticated SDK downloads instead of publishing download URLs. Firestore stores only metadata, including `receiptUploaded` after upload success. See the setup guide for cross-service consistency limits.

---

## 5. Rubric-to-feature checklist

| Requirement | Where |
|---|---|
| Login screen on a fresh launch; email/password sign-in, account creation, sign-out | `ui/auth/*`, `RoomEaseRoot`, Settings → Sign out |
| Google sign-in (Credential Manager + Firebase Auth) | `ui/auth/GoogleSignIn.kt`, `AuthRepository.signInWithGoogle` |
| Returning users skip login | `SessionViewModel` (Firebase restores the session) |
| Create household / join through an owner-approved invite, one household per account | `ui/onboarding/*`, `HouseholdRepository`, rules |
| Roster and data private to current members | `firestore.rules` + rule tests |
| Chores: create, assign, due date, assignee ticks the checkbox, live for the creator; edit; delete (creator/owner, with confirmation); repeating chores with optional rotation and Undo; weekly progress and sections | `ui/chores/*`, `ChoreRepository`, `domain/ChoreSchedule.kt` |
| Owner removes members (with an "Are you sure?" confirmation) | Settings → Members, `HouseholdRepository.removeMember`, rules |
| Expenses: select roommates, split, ledger, integer cents, deterministic leftover | `ui/expenses/*`, `domain/ExpenseSplit.kt` |
| Scan receipt: in-app CameraX, capture/preview/retake/review, on-device OCR, editable, manual fallback | `ui/expenses/ReceiptCamera.kt`, `ReceiptTextRecognizer`, `domain/ReceiptParser.kt` |
| Upload the scanned receipt; current household members view it; retry failures | `ReceiptUploadRepository`, `SharedReceiptPhoto`, `storage.rules` |
| Chat: live, sender shown, pending vs synced, saved drafts | `ui/chat/*`, `ChatRepository` |
| Mic dictation into an editable composer, permission denial and error handling | `ui/chat/SpeechToText.kt`, `ChatRoute` |
| Settings in DataStore: theme mode, default chore view, default split; each visibly applied and kept across relaunch | `data/SettingsRepository.kt`, `MainActivity`, `ChoresViewModel`, `AddExpenseViewModel` |
| Loading / empty / error / success states; 48dp touch targets; content descriptions; `sp` text | All screens (`ui/components/Components.kt`) |
| Theme.kt customized with brand colors and type (L8) | `ui/theme/*` |
| `firestore.rules`, `firebase.json`, indexes committed; deny by default | repo root |

### XP tracking (show to instructor; keep the Show & Tell proposal in sync)
| Feature | XP | Status |
|---|---|---|
| Camera (CameraX receipt scan) | 25 | Implemented |
| Messaging (Firestore household chat) | 25 | Implemented |
| DataStore settings (3 settings) | 15 | Implemented |
| Google sign-in | 10 | Implemented, Firebase configured, and device check confirmed by the team |
| **Baseline total** | **75** | |
| Receipt file upload | 20 if eligible | Implemented. The requirements say to ignore this selection if Storage requires a paid plan; do not count it without instructor clarification. |
| Speech-to-Text (dictation for the microphone category) | 25 | **Conditional: pending instructor approval.** Not counted until approved. |

---

## 6. Demo checklist (Account A, Account B in the same household, Account C as an outsider)

Completion recorded from the team's confirmation on December 3, 2026. These scenarios are retained for repeat demonstrations; they were not re-run by the documentation update.

For the full step-by-step emulator test plan (about 80 checks with expected results), see [docs/MANUAL_TEST_PLAN.md](docs/MANUAL_TEST_PLAN.md).

Use two phones or emulators, or sign out and back in on one.

- [x] **Fresh launch:** clear app data → Login screen.
- [x] **A creates an account** → Onboarding → creates "Maple House" → lands on Chores. Settings shows the invite code.
- [x] **B creates an account** → Join household → enters the code → "Waiting for approval".
- [x] **A approves B:** Settings → Join requests → Approve. B's screen joins on its own.
- [x] **C** enters the same code but is declined (or never approved). C can't see any household data.
- [x] **Chore loop:** A taps **New chore** → "Take out trash", assign to **B**, pick a due date → Save. A's checkbox is disabled.
  - B sees it under **My chores** and checks it.
  - **A's screen updates to "Completed today" without refreshing.**
- [x] **Two-way chat:** A sends → B sees it with A's name; B replies → A sees it.
  - Turn on airplane mode, send → "Sending…"; turn it back off → shows a time.
- [x] **Draft:** type a message, rotate the phone, then force-stop and reopen. The draft is still there.
- [x] **Dictation:**
  - Tap the mic → **Don't allow** → you can still type.
  - Allow → speak → the words land in the composer for review → Send.
- [x] **Receipt:** Expenses → Add expense → Scan receipt.
  - Allow the camera → capture → Retake → capture → Use photo.
  - The merchant and total are pre-filled (or a "couldn't read" message appears) and both stay editable.
  - Split between A and B → Save.
  - The ledger shows B owing half. Expand the entry and tap **Upload receipt**. After success, B can expand the same expense and view the photo. Before upload, it stays on A's phone.
- [x] **Interruption:** while the scan review is open, press Home (or take a call) and come back. The preview is still there and the camera was released.
- [x] **Settings:**
  - Dark → the whole app turns dark.
  - Default chore view: All → the Chores tab opens on All.
  - Default split: Choose manually → a new expense starts with only you selected.
  - Force-stop and reopen → all three are kept.
- [x] **Google sign-in:** sign out → Continue with Google → pick an account → lands on Onboarding (new user) or Chores (existing member).

---

## 7. Commands and checks actually run (Nov 18, 2026)

These are historical checks. Current validation is **31 unit tests, 60 security tests, a successful live-config debug build, and lint with no errors**. See [upload safety](docs/UPLOAD_SAFETY.md) and the current status table above. The team confirmed completion of the remaining device checks on December 3, 2026.

| Command | Result |
|---|---|
| `./gradlew assembleDebug` | ✅ builds |
| `./gradlew :app:testDebugUnitTest` | ✅ 28 tests, 0 failures (split and ledger math, money parsing, receipt parser, validation, invite codes, chore repeat/rotation scheduling, weekly board) |
| `./gradlew lintDebug` | ✅ 0 errors. Remaining warnings are only "newer AGP/Gradle/Compose BOM available". I didn't upgrade the toolchain. |
| `cd firestore-tests && npm test` | ✅ **39 rule tests pass** (re-run after adding repeating chores, undo, edits, chore deletion and member removal) on the Firestore emulator: unauthenticated users, signed-in outsiders, self-granted membership, invite-code hijack, self-approval, second household, forged chore creator, non-assignee completion, assignee editing other fields, forged payer, non-member participants, fractional cents, duplicate participants, extra (image) fields, append-only ledger, forged sender IDs, message edits and deletes |

**Smoke test on the Android 17 emulator against the local Auth + Firestore emulators.** Account A was driven through the UI; Account B and outsider C used their own ID tokens over the emulator's REST API, so the rules applied to them too.
- ✅ A fresh launch shows Login; sign-up routes to Onboarding with the right name; A creates a household.
- ✅ B can't read the household before joining, and B's attempt to make itself a member is **denied**. B requests to join, **A approves in Settings**, and B completes the join.
- ✅ A assigns "Take out trash" to B in the UI. A can't complete it (disabled checkbox).
- ✅ B completes it, and **A's Chores screen updates live** to "Completed today".
- ✅ Outsider C: reading chores, completing the chore and posting a message are all **denied**. B forging a sender ID or renaming the chore is **denied**.
- ✅ Chat both ways (B → A shown with B's name; A → B readable by B). The chat draft survived rotating to landscape and back.
- ✅ Microphone permission denied → explanatory message, typing still works.
- ⚠️ The Android emulator process exited as soon as dictation began recording. That points to the emulator's host-microphone bridge, but it isn't confirmed. Restarting the emulator from the terminal then hung on boot, so the checks below were **not** run on a device.

## 8. Final submission status
- **Completed backend setup:** email/password and Google providers enabled; signing fingerprints registered; live Android configuration downloaded locally; Firestore and Storage rules deployed; protected Storage bucket and receipt quotas initialized. The project owner enabled Blaze. A project-only USD $1/month budget alert is configured; it is not a spending cap.
- **Device checks completed (team-confirmed December 3, 2026):** receipt scan/OCR/save/upload/view, settings persistence, interruption recovery, real-speech dictation, and Google sign-in.
- **Instructor:** approval for Speech-to-Text as the microphone XP category.
- **Submission packaging:** private APK delivery and pitch-slide access are complete. The public website is live, the Show & Tell 1 update and individual contributions are documented, and Raheel is adding the final screenshots.

---

## AI usage disclosure

Claude (Anthropic) assisted with the initial Android implementation, Firebase rules, tests, and documentation. OpenAI Codex / ChatGPT assisted with repository review, receipt uploads, Google sign-in integration, upload-abuse protections, tests, Firebase configuration/deployment, documentation, and submission/webpage preparation. AI assistance was used to generate and revise code and explain implementation choices.

Automated checks and remaining manual checks are reported separately above. The submitting team is responsible for reviewing the generated work, accurately recording its own contributions, and understanding and explaining the code and design decisions during the demonstration.
