package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.webkit.MimeTypeMap
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class VideoMetadata(
    val durationSeconds: Long = 0L,
    val thumbnailDataUri: String? = null
)

sealed interface MediaUploadResult {
    data class Success(val downloadUrl: String) : MediaUploadResult
    data object StorageUnavailable : MediaUploadResult
    data object SignInRequired : MediaUploadResult
    data class FileTooLarge(val maxMb: Int) : MediaUploadResult
    data class Failure(val message: String) : MediaUploadResult
}

object MediaUploadHelper {
    const val MAX_IMAGE_BYTES = 10L * 1024L * 1024L
    const val MAX_VIDEO_BYTES = 100L * 1024L * 1024L

    const val STARTER_LONG_VIDEO_URL = "https://media.w3.org/2010/05/sintel/trailer.mp4"
    const val STARTER_SHORT_VIDEO_URL = "https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4"

    private val DEPRECATED_SAMPLE_URL_MAP = mapOf(
        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4" to STARTER_LONG_VIDEO_URL,
        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4" to STARTER_SHORT_VIDEO_URL
    )

    /**
     * Resolves known deprecated Google sample URLs (which now return HTTP 403)
     * to verified public HTTPS MP4 streams while leaving all user URLs untouched.
     */
    fun resolvePlayableVideoUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        return DEPRECATED_SAMPLE_URL_MAP[trimmed] ?: trimmed
    }

    fun isLocalOnlyUri(url: String): Boolean {
        val trimmed = url.trim().lowercase()
        return trimmed.startsWith("content://") ||
            trimmed.startsWith("file://") ||
            trimmed.startsWith("/")
    }

    fun isRemoteMediaUrl(url: String): Boolean {
        val trimmed = url.trim().lowercase()
        return trimmed.startsWith("https://") || trimmed.startsWith("http://")
    }

    suspend fun extractVideoMetadata(context: Context, uri: Uri): VideoMetadata =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val durationMs = retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                val durationSec = if (durationMs > 0L) (durationMs / 1000L).coerceAtLeast(1L) else 0L
                val frame = retriever.getFrameAtTime(
                    minOf(durationMs * 500L, 1_000_000L),
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: retriever.frameAtTime
                val thumbUri = frame?.let { compressBitmapToDataUri(it) }
                frame?.recycle()
                VideoMetadata(durationSeconds = durationSec, thumbnailDataUri = thumbUri)
            } catch (_: Exception) {
                VideoMetadata()
            } finally {
                runCatching { retriever.release() }
            }
        }

    suspend fun copyMediaToInternalStorage(
        context: Context,
        uri: Uri,
        subDir: String = "private_media",
        fallbackExtension: String = "mp4"
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, subDir).apply { mkdirs() }
            val ext = resolveExtension(context, uri, fallbackExtension)
            val destFile = File(dir, "${UUID.randomUUID()}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                }
            } ?: return@withContext null
            if (destFile.length() <= 0L) {
                destFile.delete()
                return@withContext null
            }
            Uri.fromFile(destFile)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun uploadImageToStorage(
        context: Context,
        uri: Uri,
        onProgress: (Float) -> Unit = {}
    ): MediaUploadResult = uploadMediaToStorage(
        context = context,
        uri = uri,
        isVideo = false,
        onProgress = onProgress
    )

    suspend fun uploadVideoToStorage(
        context: Context,
        uri: Uri,
        onProgress: (Float) -> Unit = {}
    ): MediaUploadResult = uploadMediaToStorage(
        context = context,
        uri = uri,
        isVideo = true,
        onProgress = onProgress
    )

    private suspend fun uploadMediaToStorage(
        context: Context,
        uri: Uri,
        isVideo: Boolean,
        onProgress: (Float) -> Unit
    ): MediaUploadResult = withContext(Dispatchers.IO) {
        val uid = Firebase.auth.currentUser?.uid ?: return@withContext MediaUploadResult.SignInRequired
        val maxBytes = if (isVideo) MAX_VIDEO_BYTES else MAX_IMAGE_BYTES
        val maxMb = if (isVideo) 100 else 10
        val fileSize = queryFileSize(context, uri)
        if (fileSize != null && fileSize > maxBytes) {
            return@withContext MediaUploadResult.FileTooLarge(maxMb)
        }

        val mimeType = resolveMimeType(context, uri, isVideo)
        val ext = resolveExtension(context, uri, if (isVideo) "mp4" else "jpg")
        val uploadId = UUID.randomUUID().toString().replace("-", "").take(16)
        val remotePath = "posts/$uid/$uploadId/${if (isVideo) "video" else "image"}.$ext"

        try {
            val storageRef = Firebase.storage.reference.child(remotePath)
            val metadata = StorageMetadata.Builder()
                .setContentType(mimeType)
                .build()
            val task = storageRef.putFile(uri, metadata)
            task.addOnProgressListener { snap ->
                if (snap.totalByteCount > 0L) {
                    onProgress((snap.bytesTransferred.toFloat() / snap.totalByteCount.toFloat()).coerceIn(0f, 1f))
                }
            }
            task.await()
            val downloadUrl = storageRef.downloadUrl.await().toString()
            onProgress(1f)
            MediaUploadResult.Success(downloadUrl)
        } catch (e: StorageException) {
            when (e.errorCode) {
                StorageException.ERROR_BUCKET_NOT_FOUND,
                StorageException.ERROR_PROJECT_NOT_FOUND -> MediaUploadResult.StorageUnavailable
                StorageException.ERROR_NOT_AUTHENTICATED -> MediaUploadResult.SignInRequired
                StorageException.ERROR_OBJECT_NOT_FOUND -> {
                    // Firebase Storage returns HTTP 404 when the default bucket isn't provisioned yet
                    if (e.httpResultCode == 404 || e.message?.contains("Not Found", ignoreCase = true) == true) {
                        MediaUploadResult.StorageUnavailable
                    } else {
                        MediaUploadResult.Failure(e.localizedMessage ?: "Upload failed")
                    }
                }
                else -> {
                    if (e.httpResultCode == 404) {
                        MediaUploadResult.StorageUnavailable
                    } else {
                        MediaUploadResult.Failure(e.localizedMessage ?: "Upload failed (${e.errorCode})")
                    }
                }
            }
        } catch (e: Exception) {
            val msg = e.localizedMessage.orEmpty()
            if (msg.contains("404") || msg.contains("Not Found", ignoreCase = true)) {
                MediaUploadResult.StorageUnavailable
            } else {
                MediaUploadResult.Failure(msg.ifBlank { "Upload failed" })
            }
        }
    }

    private fun queryFileSize(context: Context, uri: Uri): Long? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveMimeType(context: Context, uri: Uri, isVideo: Boolean): String {
        val detected = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        if (!detected.isNullOrBlank()) {
            if (isVideo && detected in setOf("video/mp4", "video/webm", "video/quicktime")) return detected
            if (!isVideo && detected in setOf("image/jpeg", "image/png", "image/webp", "image/gif")) return detected
        }
        return if (isVideo) "video/mp4" else "image/jpeg"
    }

    private fun resolveExtension(context: Context, uri: Uri, fallback: String): String {
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        val fromMime = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
        return fromMime?.takeIf { it.isNotBlank() } ?: fallback
    }

    private fun compressBitmapToDataUri(original: Bitmap): String? {
        return try {
            val maxDim = 640
            val ratio = minOf(
                maxDim.toFloat() / original.width.coerceAtLeast(1),
                maxDim.toFloat() / original.height.coerceAtLeast(1),
                1f
            )
            val targetW = (original.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (original.height * ratio).toInt().coerceAtLeast(1)
            val scaled = if (ratio < 1f) {
                Bitmap.createScaledBitmap(original, targetW, targetH, true)
            } else {
                original
            }
            val out = ByteArrayOutputStream()
            var quality = 74
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            while (out.size() > 160_000 && quality > 35) {
                out.reset()
                quality -= 12
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            }
            if (scaled !== original) scaled.recycle()
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            "data:image/jpeg;base64,$b64"
        } catch (_: Exception) {
            null
        }
    }
}
