package edu.virginia.cs4720.roomease.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File

/** Bounded, upright JPEG for upload; remove EXIF location and other camera metadata. */
internal fun encodeReceipt(file: File): ByteArray {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Couldn't read this receipt photo. Please retake it." }
    var sample = 1
    while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
    val original = requireNotNull(BitmapFactory.decodeFile(file.path,
        BitmapFactory.Options().apply { inSampleSize = sample })) { "Couldn't read this receipt photo." }
    val exif = ExifInterface(file)
    val transform = Matrix().apply {
        if (exif.isFlipped) postScale(-1f, 1f)
        postRotate(exif.rotationDegrees.toFloat())
    }
    val upright = Bitmap.createBitmap(original, 0, 0, original.width, original.height, transform, true)
    return try {
        ByteArrayOutputStream().use { stream ->
            check(upright.compress(Bitmap.CompressFormat.JPEG, 90, stream)) { "Couldn't prepare this photo for upload." }
            stream.toByteArray().also {
                require(it.size.toLong() <= ReceiptUploadRepository.MAX_BYTES) { "Receipt is too large to upload. Please retake it." }
            }
        }
    } finally {
        if (upright !== original) upright.recycle()
        original.recycle()
    }
}
