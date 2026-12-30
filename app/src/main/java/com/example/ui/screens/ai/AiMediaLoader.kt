package com.example.ui.screens.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

private const val MAX_IMAGE_DIM_PX = 1280
private const val IMAGE_JPEG_QUALITY = 82
private const val MAX_VIDEO_BYTES = 18L * 1024L * 1024L // Stay safely under Gemini's 20 MB inline payload limit

data class PendingMediaAttachment(
    val id: String = UUID.randomUUID().toString(),
    val kind: String, // "image" or "video"
    val label: String,
    val mimeType: String,
    val bytes: ByteArray,
    val previewUri: String
) {
    fun toInfo(): AiAttachmentInfo = AiAttachmentInfo(
        kind = kind,
        label = label,
        mimeType = mimeType,
        sizeBytes = bytes.size.toLong(),
        previewUri = previewUri
    )

    override fun equals(other: Any?): Boolean = other is PendingMediaAttachment && other.id == id
    override fun hashCode(): Int = id.hashCode()
}

sealed interface MediaLoadResult {
    data class Success(val attachment: PendingMediaAttachment) : MediaLoadResult
    data class Error(val message: String) : MediaLoadResult
}

object AiMediaLoader {
    suspend fun load(context: Context, uri: Uri): MediaLoadResult = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rawMime = resolver.getType(uri).orEmpty().lowercase()
        val displayName = queryDisplayName(context, uri)
        val isVideo = rawMime.startsWith("video/")

        return@withContext if (isVideo) {
            loadVideo(context, uri, rawMime.ifBlank { "video/mp4" }, displayName ?: "Video")
        } else {
            loadImage(context, uri, displayName ?: "Photo")
        }
    }

    private fun loadImage(context: Context, uri: Uri, label: String): MediaLoadResult {
        return runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return MediaLoadResult.Error("Could not read image dimensions.")
            }
            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_IMAGE_DIM_PX)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
                ?: return MediaLoadResult.Error("Could not decode the selected image.")

            val scaled = scaleDownIfNeeded(decoded, MAX_IMAGE_DIM_PX)
            val outStream = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, IMAGE_JPEG_QUALITY, outStream)
            val bytes = outStream.toByteArray()

            val previewFile = savePreviewFile(context, "img_${System.currentTimeMillis()}.jpg", bytes)
            if (scaled !== decoded) decoded.recycle()
            scaled.recycle()

            MediaLoadResult.Success(
                PendingMediaAttachment(
                    kind = "image",
                    label = label,
                    mimeType = "image/jpeg",
                    bytes = bytes,
                    previewUri = Uri.fromFile(previewFile).toString()
                )
            )
        }.getOrElse { e ->
            MediaLoadResult.Error(e.localizedMessage ?: "Failed to load selected image.")
        }
    }

    private fun loadVideo(context: Context, uri: Uri, mimeType: String, label: String): MediaLoadResult {
        return runCatching {
            val resolver = context.contentResolver
            val declaredSize = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            if (declaredSize > MAX_VIDEO_BYTES) {
                val mb = declaredSize / (1024.0 * 1024.0)
                return MediaLoadResult.Error(
                    "Video is ${"%.1f".format(mb)} MB. Please pick a shorter clip under 18 MB."
                )
            }

            val bytes = resolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(chunk)
                    if (read == -1) break
                    total += read
                    if (total > MAX_VIDEO_BYTES) {
                        return MediaLoadResult.Error("Video exceeds the 18 MB inline limit. Pick a shorter clip.")
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            } ?: return MediaLoadResult.Error("Could not open the selected video.")

            val thumbUri = extractVideoThumbnail(context, uri)
            MediaLoadResult.Success(
                PendingMediaAttachment(
                    kind = "video",
                    label = label,
                    mimeType = mimeType,
                    bytes = bytes,
                    previewUri = thumbUri
                )
            )
        }.getOrElse { e ->
            MediaLoadResult.Error(e.localizedMessage ?: "Failed to load selected video.")
        }
    }

    private fun extractVideoThumbnail(context: Context, uri: Uri): String {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return ""
            val scaled = scaleDownIfNeeded(frame, 480)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 75, baos)
            val file = savePreviewFile(context, "vid_${System.currentTimeMillis()}.jpg", baos.toByteArray())
            if (scaled !== frame) frame.recycle()
            scaled.recycle()
            Uri.fromFile(file).toString()
        } catch (_: Exception) {
            ""
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun savePreviewFile(context: Context, fileName: String, bytes: ByteArray): File {
        val dir = File(context.cacheDir, "ai_media").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { it.write(bytes) }
        return file
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        val largest = max(width, height)
        while (largest / sample > maxDim * 2) sample *= 2
        return sample
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val largest = max(w, h)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).roundToInt().coerceAtLeast(1),
            (h * ratio).roundToInt().coerceAtLeast(1),
            true
        )
    }
}
