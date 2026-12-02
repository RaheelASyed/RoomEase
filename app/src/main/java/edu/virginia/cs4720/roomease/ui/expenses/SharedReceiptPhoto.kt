package edu.virginia.cs4720.roomease.ui.expenses

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext

/** Download only while expanded. Keep remote images in memory, never in a shared disk cache. */
@Composable
fun SharedReceiptPhoto(expenseId: String, download: suspend (String) -> ByteArray) {
    var retry by remember(expenseId) { mutableIntStateOf(0) }
    var failed by remember(expenseId) { mutableStateOf(false) }
    val bitmap by produceState<ImageBitmap?>(null, expenseId, retry) {
        value = null
        failed = false
        try {
            val bytes = download(expenseId)
            value = withContext(Dispatchers.Default) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
                checkNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
                    BitmapFactory.Options().apply { inSampleSize = sample })).asImageBitmap()
            }
        } catch (_: TimeoutCancellationException) {
            failed = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }
    Column {
        when {
            failed -> {
                Text("Couldn't load the shared receipt. Check your connection and try again.", color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { retry++ }) { Text("Retry receipt download") }
            }
            bitmap != null -> Image(checkNotNull(bitmap), contentDescription = "Receipt shared with your household",
                modifier = Modifier.fillMaxWidth().height(240.dp))
            else -> CircularProgressIndicator()
        }
    }
}
