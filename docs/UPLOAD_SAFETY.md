# Receipt upload limits

The Android app alone cannot secure a billable backend. Firestore and Storage rules enforce these limits even for a modified client:

| Limit | Enforcement |
|---|---|
| 1,000 receipt reservations for the entire project, for its lifetime | Atomic Firestore counter; clients cannot initialize, reset, lower, delete or re-enable it |
| 20 new reservations per account in a rolling 24-hour window | Atomic per-UID counter, validated with server time |
| At least 60 seconds between new reservations per account | Server timestamp check, shared across devices |
| One JPEG, up to 2 MiB, per reservation | Storage rules require the matching immutable permit and exact path |
| No replacement or deletion by clients | Object must be absent; no update/delete permission, regardless of receiptUploaded flag |
| Only the payer, while a current member, uploads | Permit creation checks the existing expense payer; Storage checks membership and permit |
| A reservation expires for new uploads after 24 hours | Storage checks permit.createdAt against request.time |

1,000 files × 2 MiB bounds app-authorized receipt payload storage to about **1.95 GiB**. It does not bound other project services, metadata, administrative changes, or charges for requests/downloads. Failed or abandoned reservations still consume a slot: there is no client refund, since refunding would enable upload/delete/reset loops. Expired reservations do not reset the global counter. Only a trusted administrator can reset these limits deliberately; do not do that automatically.

## How reservations work

Before transferring bytes, the app atomically creates `receiptUploadPermits/{expenseId}`, increments `receiptUploadControl/global`, and advances `receiptUploadLimits/{uid}`. Rules require all three related writes. Multiple permits cannot share one counter increment, and concurrent transactions cannot go above 1,000.

Permits contain `uid`, `householdId`, `expenseId` and a server `createdAt`. They cannot be modified or deleted by a client. Deleting/recreating an expense or changing households cannot reclaim the reservation or redirect it to another household. Storage checks membership plus the permit, staying within its two-document rule-lookup limit.

Uploads are explicit button actions. There is no automatic upload loop, polling uploader, or background retry worker. A Mutex serializes transfers in each app instance, and each operation has a two-minute timeout that cancels its Storage task. Repeated taps on the same entry are ignored while it is busy. A retry first checks object metadata: if the file already exists, it repairs the availability flag instead of transferring the photo again. A partially failed attempt uses the same permit/path rather than creating additional files. New upload reservations need a connection.

## Initialize once, without resetting existing counts

From `firestore-tests`, with Firebase CLI dependencies installed:

```powershell
# Explicit live administration, using the Firebase CLI's signed-in account:
node init-upload-control.cjs --project YOUR_PROJECT_ID --live
```

For the local app demo, run this after starting the emulators:

```powershell
$env:FIRESTORE_EMULATOR_HOST = '127.0.0.1:8080'
node init-upload-control.cjs --project demo-roomease
```

This script only creates a missing control document using an `exists: false` precondition. If one exists, it preserves the count and enabled flag. App clients have no permission to initialize it. Missing or disabled control fails closed for new reservations.

## Pausing uploads

In the privileged Firebase Console, set `receiptUploadControl/global.enabled` to `false` to stop **new reservations**. Existing permits can still upload until their 24-hour expiry. To stop every upload immediately, deploy Storage rules that deny all writes. Do not delete/reset counters or permits as a cleanup mechanism.

## Limits of cost protection

These protections prevent an app loop or ordinary client from creating a million receipt files. They are **not an absolute spending cap**. Authorized members could repeatedly request existing images or make rejected requests; Storage rule lookups can incur Firestore reads. Other app flows such as expense creation and chat also have their own billable operations. Privileged administrators and service accounts bypass client rules.

Use project budget alerts as monitoring, not a promised cutoff. App Check can add another abuse barrier once a production attestation provider is configured and tested; enforcing it prematurely would block the class demo. A strict monetary cap across all Firebase traffic would require further backend/infrastructure controls, not a disabled button or a budget email.

## Verification

`npm test` now runs `rules.test.mjs`, `storage.test.mjs`, and `upload-limits.test.mjs` sequentially against local emulators. Tests bypass the Android UI and attempt rapid reservations, missing counter writes, counter resets, forged identities, daily-limit bypasses, the 1,000/1,001 boundary, concurrent final-slot reservations, missing/expired permits, oversized images, and overwrite before receiptUploaded is written.

For this change: **60 security tests passed**, the live-config debug APK built, **31 unit tests passed**, and lint reported **0 errors / 6 dependency update warnings**. The quota and Storage rules were deployed to the configured Firebase project and compared to the tested files. The Storage bucket uses `US-EAST1`, uniform access, and enforced public access prevention. The global counter was initialized without changing household data. A **USD $1/month project-only alert** was created with 50%, 90%, and 100% thresholds, notifying billing recipients and project owners; it is not a hard spending cap.

Live cross-service Storage rules also need the `roles/firebaserules.firestoreServiceAgent` role on the project's Firebase Storage service agent. This was explicitly configured and verified. Firebase CLI non-interactive deployment can skip the permission prompt, so successful rule compilation alone does not prove this IAM prerequisite. The team confirmed on-device receipt transfer and Google account-picker checks on December 3, 2026; these team-reported acceptance results are separate from the automated checks above.
