# Receipt uploads and Google sign-in

The app implements optional upload of the same receipt captured by CameraX. Speech-to-text remains the chat microphone feature; messages are not automatically sent after dictation.

## Receipt uploads

1. Scan a receipt, review the OCR suggestions, and save the expense.
2. Expand its entry in the Expenses ledger. Once the expense has synced, the payer can tap **Upload receipt**.
3. The app creates an upright, resized JPEG without EXIF metadata and uploads it to `households/{householdId}/expenses/{expenseId}/receipt.jpg`.
4. Only after upload completion does it set `receiptUploaded: true`. Other current household members can then expand the expense to download and view the receipt.

Uploads show a busy state and failures offer **Retry receipt upload**. The local image remains available; retries reuse the expense's object path. Uploads require a connection and time out after two minutes. Rotation retains the ViewModel operation; process death or leaving the screen can interrupt it, after which the user can retry from the saved ledger entry. Downloads show loading/error/retry states, use authenticated Firebase SDK access, and keep remote image data in memory rather than a shared disk cache.

Storage rules allow only the expense payer, while still a member, to create a JPEG up to 2 MiB using an immutable upload permit. The project has a lifetime cap of 1,000 reservations, with 20 per account per rolling 24 hours and a 60-second cooldown. Current members may read. Objects cannot be overwritten or deleted by clients, even before the availability flag is written. Membership and the permit require two Storage rule lookups. See [upload limits, initialization and cost limitations](UPLOAD_SAFETY.md). Rules validate MIME metadata and size; the Android encoder produces JPEG bytes, but rules cannot inspect the binary encoding.

Firestore permits only the payer to change `receiptUploaded` from absent/false to true, without changing the money or other fields. There is no atomic transaction spanning Storage and Firestore: this flag is a UI availability marker, not a security authority. Firestore rules cannot prove bytes exist in Storage. If upload succeeds but the flag write fails, retry checks object metadata and repairs the flag without re-uploading. Storage authorization depends on membership and a permanently consumed permit, not the availability flag. A malicious payer can mark their own missing receipt as uploaded; the viewer then reports a download error. Client deletion of expenses can orphan uploaded files; administrative cleanup is manual. Previously downloaded images cannot be revoked from someone who already saved a copy.

### Local demo (emulators, no billing needed)

From `firestore-tests`, install the existing dependencies with `npm ci`, then run `npm test` for the Firestore and Storage rule suites. They run files sequentially against `demo-roomease` so database resets cannot interfere with cross-service lookups.

To use the Android app, start Auth, Firestore and Storage:

```powershell
.\firestore-tests\node_modules\.bin\firebase.cmd emulators:start --only auth,firestore,storage --project demo-roomease
```

In another terminal:

```powershell
adb reverse tcp:9099 tcp:9099
adb reverse tcp:8080 tcp:8080
adb reverse tcp:9199 tcp:9199
.\gradlew.bat installDebug '-Proomease.useEmulator=true'
```

The explicit debug flag selects `config/emulator/firebase-demo.json`; these are fake local identifiers, not credentials for a live project. Initialize the emulator's receipt control once using the instructions in [UPLOAD_SAFETY.md](UPLOAD_SAFETY.md) before trying an upload. The demo config has no Google OAuth client. Normal builds never fall back to it, and release builds always disable emulator connections.

### Live Storage setup (done)

Cloud Storage for Firebase requires the Blaze plan ([official Android setup](https://firebase.google.com/docs/storage/android/start)). The project owner turned on Blaze on purpose for receipt uploads. The live project is now set up:

1. The default Storage bucket exists (`US-EAST1`, uniform access, public access prevention enforced), with restricted rules and never public test rules.
2. The updated Android `google-services.json` with `storage_bucket` is in `app/google-services.json` (git-ignored) on the build machines.
3. `firestore.rules` and `storage.rules` are deployed and match the tested files. The Storage service agent has `roles/firebaserules.firestoreServiceAgent`, which the cross-service rules need ([Firebase cross-service rules](https://firebase.google.com/docs/storage/security/rules-conditions)).
4. The receipt upload counter is set up (see [UPLOAD_SAFETY.md](UPLOAD_SAFETY.md)), and there is a USD $1/month budget alert. The alert only notifies; it is not a spending cap.

To redeploy after changing the rules: `firebase deploy --only firestore:rules,firestore:indexes,storage --project YOUR_PROJECT_ID`.

What's left: install a normal debug build (without the emulator property) and test it with two household accounts plus an outsider.

## Google sign-in

The Login button uses Credential Manager's explicit `GetSignInWithGoogleOption`, then passes the ID token to Firebase Auth. New users get a private routing document and household onboarding; returning users follow their existing membership. Cancellation keeps the login screen usable. Picker disposal clears its busy state, repeated taps are guarded, and sign-out clears Credential Manager state.

Complete the project-specific setup:

1. In Firebase, confirm the registered Android package is `edu.virginia.cs4720.roomease`.
2. Enable Authentication → Sign-in method → Google and select a support email.
3. Run `.\gradlew.bat signingReport`; add each developer's debug SHA-1 and SHA-256 under Project settings → Your apps. Also add the signing key used by your demo/release build.
4. Download `google-services.json` again and put it in `app/`. It must contain a Web OAuth client (`client_type: 3`) so the plugin generates `default_web_client_id`. Do not hand-edit a fabricated OAuth ID.
5. Use a normal build: `.\gradlew.bat installDebug`. Use a physical phone or Google Play emulator with a Google account. Emulator Firebase configuration cannot validate real Google account sign-in.
6. Verify a new Google account, returning account, picker cancellation, rotation during the picker, sign-out/account switching, and no-network failure. An existing password account may need provider linking; do not silently replace it.

This machine's debug fingerprints from the signing report (re-run if the debug keystore changes):

```text
SHA-1: B5:BC:96:3B:92:FE:C0:E0:04:44:30:69:D0:81:AD:08:18:8F:9C:73
SHA-256: 35:7F:5F:65:E1:7C:5C:5E:FC:80:36:B2:8C:71:D5:79:49:94:46:0D:14:30:1E:F5:D7:55:81:C0:AC:C7:AD:BF
```

Implementation reference: [Android Credential Manager Google sign-in](https://developer.android.com/identity/sign-in/credential-manager-siwg-implementation).

## Acceptance checks

- [x] A saves a scanned receipt, explicitly uploads it, and sees the shared confirmation.
- [x] B sees the receipt on another device; an outsider and an unauthenticated request are denied.
- [x] A failed/offline upload keeps the local photo and retries without a second expense or object path.
- [x] A published receipt cannot be overwritten by another member or its payer.
- [x] A removed member cannot make new authenticated receipt downloads.
- [x] A new Google user reaches onboarding; a returning member reaches their household.
- [x] Cancel/rotate/sign-out/account switching does not leave the Login screen busy.

The team confirmed completion of the device checks, including real Google sign-in, on December 3, 2026. These are team-reported acceptance results; compilation and security-rule tests are recorded separately below.

## Validation performed for this change

| Check | Result |
|---|---|
| `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug '-Proomease.useEmulator=true' --console=plain` | Passed. 31 unit tests, 0 failures/errors. Lint: 0 errors, 6 dependency-version warnings. |
| From `firestore-tests`: `.\node_modules\.bin\firebase.cmd emulators:exec --only firestore,storage --project demo-roomease --config ../firebase.json 'node --test --test-concurrency=1 rules.test.mjs storage.test.mjs'` | Passed. 47 security tests, 0 failures. Covers payer uploads, member reads, outsider/unauthenticated denial, immutable published files, size/type/path checks, membership removal, and receipt metadata permissions. |
| `.\gradlew.bat signingReport --console=plain` | Printed this machine's debug fingerprints, recorded above. |
| `git diff --check` | Passed. |
| Normal build without emulator property | Initially blocked by the missing live `app/google-services.json`; after live setup, a live-config debug APK built (see README). |
| `adb devices` during automated setup | No connected device/emulator at that time. Subsequent device acceptance checks were confirmed by the team December 3, 2026. |
| Real Google sign-in, live Storage upload | Project configured: Blaze is on, the bucket exists, and rules are deployed. Device checks completed, confirmed by the team December 3, 2026. |

Dependencies were installed using the bundled pnpm (`install --ignore-scripts --lockfile=false`) because npm was not on PATH. The existing npm lockfile and dependency versions were preserved. Early runs exposed the missing live configuration and a cross-service test-project mismatch; the final passing emulator run uses the explicit demo config and one shared test project with sequential test files.
