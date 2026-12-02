package edu.virginia.cs4720.roomease

import edu.virginia.cs4720.roomease.data.ReceiptImageStore
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReceiptImageStoreTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun `committed photo remains available for upload after store recreation`() {
        val store = ReceiptImageStore(folder.root)
        val jpeg = byteArrayOf(1, 2, 3, 4)
        store.pendingFile("expense1").writeBytes(jpeg)
        assertTrue(store.commit("expense1"))
        assertFalse(store.pendingFile("expense1").exists())
        val restored = ReceiptImageStore(folder.root)
        assertTrue(restored.hasSavedReceipt("expense1"))
        assertArrayEquals(jpeg, restored.savedFile("expense1").readBytes())
    }

    @Test fun `retrying commit succeeds without replacing the saved photo`() {
        val store = ReceiptImageStore(folder.root)
        store.pendingFile("expense1").writeText("original receipt")
        assertTrue(store.commit("expense1"))
        assertTrue(store.commit("expense1"))
        assertArrayEquals("original receipt".toByteArray(), store.savedFile("expense1").readBytes())
        assertFalse(store.commit("missing"))
    }

    @Test fun `abandoning a form removes both versions without deleting other expense photos`() {
        val store = ReceiptImageStore(folder.root)
        store.pendingFile("form1").writeText("pending")
        store.savedFile("form1").writeText("committed before submission")
        store.savedFile("other").writeText("keep")
        store.discardUnsubmitted("form1")
        assertFalse(store.pendingFile("form1").exists())
        assertFalse(store.hasSavedReceipt("form1"))
        assertTrue(store.hasSavedReceipt("other"))
    }
}
