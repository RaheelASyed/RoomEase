package edu.virginia.cs4720.roomease.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withContext
import java.io.File

/** Authenticated SDK requests only: never publish a token-based download URL. */
class ReceiptUploadRepository(
    private val db: FirebaseFirestore,
    storageProvider: () -> FirebaseStorage
) {
    private val storage by lazy(storageProvider)

    private fun receipt(householdId: String, expenseId: String) =
        storage.reference.child("households/$householdId/expenses/$expenseId/receipt.jpg")

    suspend fun upload(householdId: String, expenseId: String, file: File) = withTimeout(120_000) {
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
    }

    suspend fun download(householdId: String, expenseId: String): ByteArray = withTimeout(30_000) {
        receipt(householdId, expenseId).getBytes(MAX_BYTES).await()
    }

    companion object {
        const val MAX_BYTES = 5L * 1024 * 1024
    }
}
