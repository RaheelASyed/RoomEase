package edu.virginia.cs4720.roomease.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.StorageException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/** Authenticated SDK requests only: never publish a token-based download URL. */
class ReceiptUploadRepository(
    private val db: FirebaseFirestore,
    storageProvider: () -> FirebaseStorage
) {
    private val storage by lazy(storageProvider)
    // One transfer at a time per running app; no automatic upload loop or retry worker.
    private val transferLock = Mutex()

    private fun receipt(householdId: String, expenseId: String) =
        storage.reference.child("households/$householdId/expenses/$expenseId/receipt.jpg")

    suspend fun upload(householdId: String, expenseId: String, file: File) = transferLock.withLock { withTimeout(120_000) {
        require(file.isFile && file.length() > 0) { "The receipt photo is missing. Please retake it." }
        val expense = db.collection("households").document(householdId)
            .collection("expenses").document(expenseId)
        // A server read also waits until the expense is actually available to Storage rules.
        val saved = expense.get(Source.SERVER).await()
        check(saved.exists() && saved.getBoolean("hasReceipt") == true) {
            "Wait for the expense to finish syncing, then upload the receipt."
        }
        if (saved.getBoolean("receiptUploaded") == true) return@withTimeout
        val bytes = withContext(Dispatchers.IO) { encodeReceipt(file) }
        reserve(householdId, expenseId, checkNotNull(saved.getString("paidBy")))
        // A previous attempt may have completed the file but lost the flag acknowledgement.
        // Never overwrite it or upload another copy; repair only the metadata flag.
        if (exists(householdId, expenseId)) {
            expense.update("receiptUploaded", true).await()
            return@withTimeout
        }
        val task = receipt(householdId, expenseId).putBytes(
            bytes, StorageMetadata.Builder().setContentType("image/jpeg").build()
        )
        try {
            task.await()
            // Announce availability only after the complete file has reached Storage.
            expense.update("receiptUploaded", true).await()
        } catch (e: CancellationException) {
            task.cancel()
            throw e
        }
    } }

    private suspend fun exists(householdId: String, expenseId: String): Boolean = try {
        receipt(householdId, expenseId).metadata.await()
        true
    } catch (e: StorageException) {
        if (e.errorCode == StorageException.ERROR_OBJECT_NOT_FOUND) false else throw e
    }

    private suspend fun reserve(householdId: String, expenseId: String, uid: String) {
        val permit = db.collection("receiptUploadPermits").document(expenseId)
        val global = db.collection("receiptUploadControl").document("global")
        val limit = db.collection("receiptUploadLimits").document(uid)
        val denial = db.runTransaction { tx ->
            if (tx.get(permit).exists()) return@runTransaction null
            val control = tx.get(global)
            val previous = tx.get(limit)
            val now = Timestamp.now()
            if (!control.exists() || control.getBoolean("enabled") != true)
                return@runTransaction "Receipt uploads are currently paused. Your photo stays on this phone."
            val total = control.getLong("count") ?: MAX_RECEIPTS
            if (total >= MAX_RECEIPTS)
                return@runTransaction "The project's receipt limit has been reached. Contact the project owner."
            val last = previous.getTimestamp("lastReservedAt")
            if (last != null && now.seconds - last.seconds < 60)
                return@runTransaction "Please wait one minute between new receipt uploads."
            val start = previous.getTimestamp("windowStartedAt")
            val sameWindow = start != null && now.seconds - start.seconds < 24 * 60 * 60
            val count = if (sameWindow) previous.getLong("count") ?: 0L else 0L
            if (count >= 20) return@runTransaction "You've reached 20 receipt uploads in 24 hours. Please try again later."
            tx.set(permit, mapOf("uid" to uid, "householdId" to householdId,
                "expenseId" to expenseId, "createdAt" to FieldValue.serverTimestamp()))
            tx.update(global, mapOf("count" to total + 1, "lastPermitId" to expenseId,
                "updatedAt" to FieldValue.serverTimestamp()))
            tx.set(limit, mapOf("count" to count + 1,
                "windowStartedAt" to if (sameWindow) checkNotNull(start) else FieldValue.serverTimestamp(),
                "lastReservedAt" to FieldValue.serverTimestamp(), "lastPermitId" to expenseId))
            null
        }.await()
        check(denial == null) { checkNotNull(denial) }
    }

    suspend fun download(householdId: String, expenseId: String): ByteArray = withTimeout(30_000) {
        receipt(householdId, expenseId).getBytes(MAX_BYTES).await()
    }

    companion object {
        const val MAX_BYTES = 2L * 1024 * 1024
        const val MAX_RECEIPTS = 1000L
    }
}
