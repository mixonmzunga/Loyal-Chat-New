package com.example.backend.services

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.webkit.MimeTypeMap
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.backend.BackendException
import com.example.backend.firebase.AuthUserSession
import com.example.backend.firebase.FirebaseAuthService
import com.example.backend.firebase.PhoneAuthController
import com.example.backend.supabase.SupabaseClient
import com.example.backend.supabase.SupabaseJson
import com.example.backend.supabase.SupabaseRealtimeClient
import com.example.backend.validation.InputValidators
import com.example.backend.validation.StorageBucket
import com.example.backend.validation.ValidationResult
import com.example.config.BackendConfig
import com.example.model.AppearancePreferences
import com.example.model.NotificationPreferences
import com.example.model.PrivacyPreferences
import com.example.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.util.UUID

private val Context.loyalChatDataStore by preferencesDataStore(name = "loyalchat_appearance")

class LocalAppearanceStore(private val context: Context) {
    private val keyDarkMode = booleanPreferencesKey("dark_mode")
    private val keyLanguage = stringPreferencesKey("app_language")

    val preferencesFlow: Flow<AppearancePreferences> = context.loyalChatDataStore.data.map { prefs ->
        AppearancePreferences(
            darkMode = prefs[keyDarkMode] ?: false,
            compactDensity = false,
            appLanguage = prefs[keyLanguage] ?: "English"
        )
    }

    suspend fun save(prefs: AppearancePreferences) {
        context.loyalChatDataStore.edit { mutable ->
            mutable[keyDarkMode] = prefs.darkMode
            mutable[keyLanguage] = prefs.appLanguage
        }
    }
}

data class UploadedMediaResult(
    val storageUrlOrPath: String,
    val mediaCategory: String, // "image", "video", "audio", "file"
    val mimeType: String,
    val fileName: String? = null,
    val sizeBytes: Long = 0L
)

class UploadService(
    private val context: Context,
    private val supabase: SupabaseClient
) {
    private data class PreparedUploadPayload(
        val bytes: ByteArray,
        val mimeType: String
    )

    suspend fun uploadUri(
        uri: Uri,
        bucket: StorageBucket,
        ownerScopeId: String,
        onProgress: (Float) -> Unit = {}
    ): UploadedMediaResult = withContext(Dispatchers.IO) {
        val cleanScope = ownerScopeId.trim().trim('/')
        if (cleanScope.isEmpty()) {
            throw BackendException.UnauthorizedException("Sign in again before uploading media.")
        }

        val resolver = context.contentResolver
        val (displayName, reportedSize) = queryUriMetadata(uri)
        val extFromName = displayName?.substringAfterLast('.', "")?.lowercase().orEmpty()
        val rawResolverMime = resolver.getType(uri)?.lowercase()?.substringBefore(';')?.trim()
        val detectedMime = rawResolverMime
            ?.takeUnless { it == "application/octet-stream" }
            ?: mimeTypeFromExtension(extFromName)
            ?: rawResolverMime
            ?: mimeTypeFromExtension(MimeTypeMap.getFileExtensionFromUrl(uri.toString()).lowercase())

        val isLikelyImage = bucket in setOf(StorageBucket.AVATARS, StorageBucket.COVERS, StorageBucket.GROUP_MEDIA) ||
            detectedMime?.startsWith("image/") == true
        if (!isLikelyImage && reportedSize > bucket.maxBytes) {
            val maxMb = bucket.maxBytes / (1024L * 1024L)
            throw BackendException.ValidationException("File exceeds ${maxMb}MB limit for ${bucket.id}.")
        }

        val rawBytes = readUriBytesSafely(uri)

        val prepared = preparePayload(
            uri = uri,
            rawBytes = rawBytes,
            detectedMime = detectedMime,
            fileName = displayName,
            bucket = bucket
        )

        val validMime = when (val v = InputValidators.validateUpload(bucket, prepared.mimeType, prepared.bytes.size.toLong())) {
            is ValidationResult.Valid -> v.value
            is ValidationResult.Invalid -> throw BackendException.ValidationException(v.message)
        }

        val ext = extFromName.takeIf { it.isNotBlank() && !validMime.startsWith("image/") && !validMime.startsWith("video/") }
            ?: extensionForMime(validMime)
        val objectPath = buildObjectPath(scopeId = cleanScope, extension = ext)
        val resultUrl = uploadWithChatBucketFallback(
            bucket = bucket,
            objectPath = objectPath,
            bytes = prepared.bytes,
            mimeType = validMime,
            onProgress = onProgress
        )

        val category = when {
            validMime.startsWith("video/") -> "video"
            validMime.startsWith("audio/") -> "audio"
            validMime.startsWith("image/") -> "image"
            else -> "file"
        }
        val finalSize = prepared.bytes.size.toLong().takeIf { it > 0L } ?: reportedSize
        UploadedMediaResult(
            storageUrlOrPath = resultUrl,
            mediaCategory = category,
            mimeType = validMime,
            fileName = displayName ?: "Attachment.$ext",
            sizeBytes = finalSize
        )
    }

    suspend fun uploadLocalFile(
        file: java.io.File,
        bucket: StorageBucket,
        ownerScopeId: String,
        mimeType: String,
        onProgress: (Float) -> Unit = {}
    ): UploadedMediaResult = withContext(Dispatchers.IO) {
        val cleanScope = ownerScopeId.trim().trim('/')
        if (cleanScope.isEmpty()) {
            throw BackendException.UnauthorizedException("Sign in again before uploading.")
        }
        if (!file.exists() || file.length() <= 0L) {
            throw BackendException.UploadFailedException("Recorded file is empty or missing.")
        }
        val bytes = file.readBytes()
        val validMime = when (val v = InputValidators.validateUpload(bucket, mimeType, bytes.size.toLong())) {
            is ValidationResult.Valid -> v.value
            is ValidationResult.Invalid -> throw BackendException.ValidationException(v.message)
        }
        val ext = file.extension.ifBlank { extensionForMime(validMime) }
        val objectPath = buildObjectPath(scopeId = cleanScope, extension = ext)
        val resultUrl = uploadWithChatBucketFallback(
            bucket = bucket,
            objectPath = objectPath,
            bytes = bytes,
            mimeType = validMime,
            onProgress = onProgress
        )
        val category = when {
            validMime.startsWith("video/") -> "video"
            validMime.startsWith("audio/") -> "audio"
            validMime.startsWith("image/") -> "image"
            else -> "file"
        }
        UploadedMediaResult(
            storageUrlOrPath = resultUrl,
            mediaCategory = category,
            mimeType = validMime,
            fileName = file.name,
            sizeBytes = bytes.size.toLong()
        )
    }

    private suspend fun uploadWithChatBucketFallback(
        bucket: StorageBucket,
        objectPath: String,
        bytes: ByteArray,
        mimeType: String,
        onProgress: (Float) -> Unit
    ): String {
        return try {
            supabase.uploadStorage(
                bucket = bucket,
                objectPath = objectPath,
                bytes = bytes,
                mimeType = mimeType,
                upsert = false,
                onProgress = onProgress
            )
        } catch (ex: BackendException) {
            val msg = ex.message.orEmpty().lowercase()
            val isMimeRejection = (bucket == StorageBucket.CHAT_ATTACHMENTS || bucket == StorageBucket.POST_MEDIA) && (
                msg.contains("mime") || msg.contains("not supported") || msg.contains("content-type")
                )
            if (!isMimeRejection) throw ex

            val fallbackMime = when {
                mimeType.startsWith("image/") -> "image/jpeg"
                mimeType.startsWith("audio/") -> "audio/mp4"
                mimeType.startsWith("video/") -> "video/mp4"
                bucket == StorageBucket.CHAT_ATTACHMENTS -> "application/pdf"
                else -> "image/jpeg"
            }
            if (fallbackMime == mimeType) throw ex
            supabase.uploadStorage(
                bucket = bucket,
                objectPath = objectPath,
                bytes = bytes,
                mimeType = fallbackMime,
                upsert = false,
                onProgress = onProgress
            )
        }
    }

    private fun readUriBytesSafely(uri: Uri): ByteArray {
        val resolver = context.contentResolver
        return try {
            val stream = runCatching { resolver.openInputStream(uri) }.getOrNull()
                ?: runCatching { resolver.openAssetFileDescriptor(uri, "r")?.createInputStream() }.getOrNull()
                ?: throw BackendException.UploadFailedException("Could not read selected file. Try choosing it again.")
            stream.use { it.readBytes() }
        } catch (oom: OutOfMemoryError) {
            throw BackendException.UploadFailedException(
                "Selected file is too large for available memory. Try a smaller photo or video."
            )
        } catch (sec: SecurityException) {
            throw BackendException.UploadFailedException(
                "Permission to read the selected file expired. Please pick the file again."
            )
        }
    }

    private fun queryUriMetadata(uri: Uri): Pair<String?, Long> {
        var displayName: String? = null
        var sizeBytes = 0L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(
                    android.provider.OpenableColumns.DISPLAY_NAME,
                    android.provider.OpenableColumns.SIZE
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                }
            }
        }
        if (displayName.isNullOrBlank()) {
            displayName = uri.lastPathSegment?.substringAfterLast('/')
        }
        return displayName to sizeBytes
    }

    private fun preparePayload(
        uri: Uri,
        rawBytes: ByteArray,
        detectedMime: String?,
        fileName: String?,
        bucket: StorageBucket
    ): PreparedUploadPayload {
        val rawNorm = detectedMime?.lowercase()?.substringBefore(';')?.trim().orEmpty()
        val extMime = fileName?.substringAfterLast('.', "")?.let(::mimeTypeFromExtension)
        val sniffed = sniffMimeTypeFromBytes(rawBytes)
        var normalizedMime = when {
            !sniffed.isNullOrBlank() && (
                rawNorm.isBlank() ||
                    rawNorm == "application/octet-stream" ||
                    rawNorm == "image/*" ||
                    rawNorm == "video/*" ||
                    (rawNorm.startsWith("video/") && sniffed.startsWith("image/"))
                ) -> sniffed
            rawNorm.isNotBlank() && rawNorm != "application/octet-stream" && !rawNorm.endsWith("/*") -> rawNorm
            !extMime.isNullOrBlank() -> extMime
            !sniffed.isNullOrBlank() -> sniffed
            else -> rawNorm
        }
        normalizedMime = canonicalizeMimeForBucket(normalizedMime, bucket)

        val isImageBucket = bucket == StorageBucket.AVATARS ||
            bucket == StorageBucket.COVERS ||
            bucket == StorageBucket.GROUP_MEDIA

        val imageBoundsProbe = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val decodesAsImage = if (!isImageBucket && !normalizedMime.startsWith("image/") && !normalizedMime.startsWith("video/") && !normalizedMime.startsWith("audio/")) {
            runCatching {
                BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, imageBoundsProbe)
                imageBoundsProbe.outWidth > 0 && imageBoundsProbe.outHeight > 0
            }.getOrDefault(false)
        } else false

        val isImageCandidate = isImageBucket || normalizedMime.startsWith("image/") || decodesAsImage

        if (!isImageCandidate) {
            return PreparedUploadPayload(
                bytes = rawBytes,
                mimeType = normalizedMime.ifBlank { "application/octet-stream" }
            )
        }

        val maxEdgePx = when (bucket) {
            StorageBucket.AVATARS -> 1080
            StorageBucket.COVERS, StorageBucket.GROUP_MEDIA -> 1600
            else -> 1920
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val longestSide = maxOf(bounds.outWidth, bounds.outHeight)
        val needsResize = longestSide > maxEdgePx
        val needsTranscode = normalizedMime !in setOf("image/jpeg", "image/png", "image/webp")
        val exceedsSize = rawBytes.size.toLong() > bucket.maxBytes

        if (!needsResize && !needsTranscode && !exceedsSize && normalizedMime.isNotEmpty()) {
            return PreparedUploadPayload(bytes = rawBytes, mimeType = normalizedMime)
        }

        val bitmap = decodeScaledBitmap(uri, rawBytes, maxEdgePx)
            ?: return PreparedUploadPayload(
                bytes = rawBytes,
                mimeType = normalizedMime.ifBlank { "image/jpeg" }
            )

        return try {
            val compressed = compressBitmapWithinLimit(bitmap, bucket.maxBytes)
            PreparedUploadPayload(bytes = compressed, mimeType = "image/jpeg")
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    private fun decodeScaledBitmap(uri: Uri, rawBytes: ByteArray, maxEdgePx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decoded = runCatching {
                val source = ImageDecoder.createSource(java.nio.ByteBuffer.wrap(rawBytes))
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val width = info.size.width
                    val height = info.size.height
                    val longest = maxOf(width, height)
                    if (longest > maxEdgePx && longest > 0) {
                        val scale = maxEdgePx.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (width * scale).toInt().coerceAtLeast(1),
                            (height * scale).toInt().coerceAtLeast(1)
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }.getOrElse {
                runCatching {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        val width = info.size.width
                        val height = info.size.height
                        val longest = maxOf(width, height)
                        if (longest > maxEdgePx && longest > 0) {
                            val scale = maxEdgePx.toFloat() / longest.toFloat()
                            decoder.setTargetSize(
                                (width * scale).toInt().coerceAtLeast(1),
                                (height * scale).toInt().coerceAtLeast(1)
                            )
                        }
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                }.getOrNull()
            }
            if (decoded != null) return decoded
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        var sampleSize = 1
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        while (longest / sampleSize > maxEdgePx * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val sampled = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null
        val sampledLongest = maxOf(sampled.width, sampled.height)
        if (sampledLongest <= maxEdgePx || sampledLongest <= 0) {
            return sampled
        }
        val scale = maxEdgePx.toFloat() / sampledLongest.toFloat()
        val targetW = (sampled.width * scale).toInt().coerceAtLeast(1)
        val targetH = (sampled.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(sampled, targetW, targetH, true)
        if (scaled !== sampled) {
            sampled.recycle()
        }
        return scaled
    }

    private fun compressBitmapWithinLimit(bitmap: Bitmap, maxBytes: Long): ByteArray {
        val qualities = intArrayOf(88, 78, 66, 52, 40)
        var latest = ByteArray(0)
        for (quality in qualities) {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            latest = out.toByteArray()
            if (latest.size.toLong() <= maxBytes) {
                return latest
            }
        }
        return latest
    }

    companion object {
        fun mimeTypeFromExtension(ext: String?): String? = when (ext?.lowercase()?.trim()?.trimStart('.')) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "mp4" -> "video/mp4"
            "mov" -> "video/quicktime"
            "webm" -> "video/webm"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "aac" -> "audio/aac"
            "ogg" -> "audio/ogg"
            "wav" -> "audio/wav"
            "3gp" -> "audio/3gpp"
            "pdf" -> "application/pdf"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xls" -> "application/vnd.ms-excel"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "ppt" -> "application/vnd.ms-powerpoint"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "txt" -> "text/plain"
            "csv" -> "text/csv"
            "zip" -> "application/zip"
            else -> runCatching {
                if (!ext.isNullOrBlank()) MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.lowercase()) else null
            }.getOrNull()
        }

        fun extensionForMime(validMime: String): String = when (validMime.lowercase().substringBefore(';').trim()) {
            "image/jpeg", "image/jpg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "video/mp4" -> "mp4"
            "video/quicktime" -> "mov"
            "video/webm" -> "webm"
            "audio/mpeg" -> "mp3"
            "audio/mp4" -> "m4a"
            "audio/aac" -> "aac"
            "audio/ogg" -> "ogg"
            "audio/wav" -> "wav"
            "audio/webm" -> "webm"
            "audio/3gpp" -> "3gp"
            "application/pdf" -> "pdf"
            "application/msword" -> "doc"
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
            "application/vnd.ms-excel" -> "xls"
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> "xlsx"
            "application/vnd.ms-powerpoint" -> "ppt"
            "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> "pptx"
            "text/plain" -> "txt"
            "text/csv" -> "csv"
            "application/zip", "application/x-zip-compressed" -> "zip"
            else -> runCatching {
                MimeTypeMap.getSingleton().getExtensionFromMimeType(validMime)?.ifBlank { null }
            }.getOrNull() ?: "bin"
        }

        fun canonicalizeMimeForBucket(rawMime: String, bucket: StorageBucket): String {
            val m = rawMime.lowercase().substringBefore(';').trim()
            return when (m) {
                "image/jpg", "image/pjpeg" -> "image/jpeg"
                "image/x-png" -> "image/png"
                "video/m4v", "video/x-m4v", "video/mp4v-es", "video/mpeg", "video/x-mpeg" -> "video/mp4"
                "video/3gpp", "video/3gpp2", "video/3gp", "video/avi", "video/x-msvideo" ->
                    if (bucket == StorageBucket.POST_MEDIA || bucket == StorageBucket.CHAT_ATTACHMENTS) "video/mp4" else m
                "video/x-matroska" ->
                    if (bucket == StorageBucket.POST_MEDIA || bucket == StorageBucket.CHAT_ATTACHMENTS) "video/webm" else m
                else -> m
            }
        }

        fun sniffMimeTypeFromBytes(bytes: ByteArray): String? {
            if (bytes.size < 4) return null
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            val b2 = bytes[2].toInt() and 0xFF
            val b3 = bytes[3].toInt() and 0xFF
            return when {
                b0 == 0x25 && b1 == 0x50 && b2 == 0x44 && b3 == 0x46 -> "application/pdf"
                b0 == 0x50 && b1 == 0x4B && b2 == 0x03 && b3 == 0x04 -> "application/zip"
                bytes.size >= 6 && b0 == 'G'.code && b1 == 'I'.code && b2 == 'F'.code && b3 == '8'.code -> "image/gif"
                bytes.size >= 12 && b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF -> "image/jpeg"
                bytes.size >= 12 && b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47 -> "image/png"
                bytes.size >= 12 && b0 == 0x52 && b1 == 0x49 && b2 == 0x46 && b3 == 0x46 &&
                    bytes[8].toInt() == 'W'.code && bytes[9].toInt() == 'E'.code &&
                    bytes[10].toInt() == 'B'.code && bytes[11].toInt() == 'P'.code -> "image/webp"
                bytes.size >= 12 && bytes[4].toInt() == 'f'.code && bytes[5].toInt() == 't'.code &&
                    bytes[6].toInt() == 'y'.code && bytes[7].toInt() == 'p'.code -> {
                    val brand = String(bytes, 8, 4, Charsets.US_ASCII)
                    when {
                        brand in setOf("heic", "heix", "hevc", "hevx", "heim", "heis", "mif1", "msf1") -> "image/heic"
                        brand in setOf("avif", "avis") -> "image/avif"
                        brand == "qt  " -> "video/quicktime"
                        brand == "M4A " || brand == "M4B " -> "audio/mp4"
                        else -> "video/mp4"
                    }
                }
                b0 == 0x1A && b1 == 0x45 && b2 == 0xDF && b3 == 0xA3 -> "video/webm"
                else -> null
            }
        }

        fun buildObjectPath(
            scopeId: String,
            extension: String,
            timestampMillis: Long = System.currentTimeMillis(),
            randomSuffix: String = UUID.randomUUID().toString().take(8)
        ): String {
            val cleanScope = scopeId.trim().trim('/')
            val cleanExt = extension.trim().trimStart('.').ifBlank { "bin" }
            return "$cleanScope/${timestampMillis}_$randomSuffix.$cleanExt"
        }

        suspend fun downloadToCacheFile(
            context: Context,
            url: String,
            subdir: String,
            preferredFileName: String
        ): Result<java.io.File> = withContext(Dispatchers.IO) {
            runCatching {
                val folder = java.io.File(context.cacheDir, subdir).apply { mkdirs() }
                val safeName = preferredFileName
                    .replace(Regex("[^A-Za-z0-9._-]"), "_")
                    .ifBlank { "attachment_${System.currentTimeMillis()}" }
                val target = java.io.File(folder, safeName)
                if (url.startsWith("file://") || url.startsWith("/")) {
                    val src = java.io.File(url.removePrefix("file://"))
                    if (src.exists() && src.length() > 0L) {
                        if (src.absolutePath == target.absolutePath) return@runCatching src
                        src.copyTo(target, overwrite = true)
                        return@runCatching target
                    }
                }
                if (url.startsWith("content://")) {
                    val parsedUri = Uri.parse(url)
                    context.contentResolver.openInputStream(parsedUri)?.use { input ->
                        target.outputStream().use { out -> input.copyTo(out) }
                    } ?: throw IllegalStateException("Could not open local attachment.")
                    return@runCatching target
                }
                if (target.exists() && target.length() > 0L) {
                    return@runCatching target
                }
                val client = OkHttpClient()
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Download failed (${resp.code})")
                    }
                    val body = resp.body ?: throw IllegalStateException("Empty response body")
                    target.outputStream().use { out ->
                        body.byteStream().use { input -> input.copyTo(out) }
                    }
                }
                target
            }
        }

        fun openFileWithIntent(
            context: Context,
            file: java.io.File,
            mimeType: String
        ): Result<Unit> = runCatching {
            val contentUri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val resolvedMime = mimeType.substringBefore(';').trim()
                .ifBlank { mimeTypeFromExtension(file.extension) ?: "*/*" }
            val viewIntent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, resolvedMime)
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = android.content.Intent.createChooser(viewIntent, "Open ${file.name}").apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }

        fun shareFileWithIntent(
            context: Context,
            file: java.io.File,
            mimeType: String,
            caption: String? = null
        ): Result<Unit> = runCatching {
            val contentUri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val resolvedMime = mimeType.substringBefore(';').trim()
                .ifBlank { mimeTypeFromExtension(file.extension) ?: "image/jpeg" }
            val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = resolvedMime
                putExtra(android.content.Intent.EXTRA_STREAM, contentUri)
                if (!caption.isNullOrBlank()) {
                    putExtra(android.content.Intent.EXTRA_TEXT, caption)
                }
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = android.content.Intent.createChooser(shareIntent, "Share via").apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }

        suspend fun saveImageToGallery(
            context: Context,
            sourceFile: java.io.File,
            displayName: String = "LoyalChat_${System.currentTimeMillis()}.jpg",
            mimeType: String = "image/jpeg"
        ): Result<String> = withContext(Dispatchers.IO) {
            runCatching {
                val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                val resolver = context.contentResolver
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, safeName)
                    put(android.provider.MediaStore.Images.Media.MIME_TYPE, mimeType)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(
                            android.provider.MediaStore.Images.Media.RELATIVE_PATH,
                            "${android.os.Environment.DIRECTORY_PICTURES}/LoyalChat"
                        )
                        put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val itemUri = resolver.insert(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    values
                ) ?: throw IllegalStateException("Could not create gallery entry.")
                resolver.openOutputStream(itemUri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: throw IllegalStateException("Could not write image to gallery.")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val done = android.content.ContentValues().apply {
                        put(android.provider.MediaStore.Images.Media.IS_PENDING, 0)
                    }
                    resolver.update(itemUri, done, null, null)
                }
                safeName
            }
        }

        suspend fun saveVideoToGallery(
            context: Context,
            sourceFile: java.io.File,
            displayName: String = "LoyalChat_${System.currentTimeMillis()}.mp4",
            mimeType: String = "video/mp4"
        ): Result<String> = withContext(Dispatchers.IO) {
            runCatching {
                val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                val resolver = context.contentResolver
                val cleanMime = mimeType.substringBefore(';').trim().ifBlank { "video/mp4" }
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Video.Media.DISPLAY_NAME, safeName)
                    put(android.provider.MediaStore.Video.Media.MIME_TYPE, cleanMime)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(
                            android.provider.MediaStore.Video.Media.RELATIVE_PATH,
                            "${android.os.Environment.DIRECTORY_MOVIES}/LoyalChat"
                        )
                        put(android.provider.MediaStore.Video.Media.IS_PENDING, 1)
                    }
                }
                val itemUri = resolver.insert(
                    android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    values
                ) ?: throw IllegalStateException("Could not create video gallery entry.")
                resolver.openOutputStream(itemUri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: throw IllegalStateException("Could not write video to gallery.")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val done = android.content.ContentValues().apply {
                        put(android.provider.MediaStore.Video.Media.IS_PENDING, 0)
                    }
                    resolver.update(itemUri, done, null, null)
                }
                safeName
            }
        }
    }
}

data class LoadedUserSettings(
    val privacy: PrivacyPreferences = PrivacyPreferences(),
    val notifications: NotificationPreferences = NotificationPreferences(),
    val appearance: AppearancePreferences = AppearancePreferences(),
    val blockedUserIds: Set<String> = emptySet(),
    val blockedUsers: List<UserProfile> = emptyList()
)

class SettingsService(
    private val supabase: SupabaseClient,
    private val profileService: ProfileAndFollowService,
    private val authService: PhoneAuthController,
    private val httpClient: OkHttpClient = OkHttpClient()
) {
    suspend fun fetchUserSettings(currentProfileId: String): LoadedUserSettings {
        val settingsRow = supabase.select(
            table = "user_settings",
            queryParams = mapOf("user_id" to "eq.$currentProfileId", "limit" to "1")
        ).firstOrNull()

        val blockedRows = supabase.select(
            table = "blocked_users",
            queryParams = mapOf("blocker_id" to "eq.$currentProfileId")
        )
        val blockedIds = blockedRows.mapNotNull { SupabaseRowMapper.asStr(it, "blocked_id") }.toSet()
        val blockedProfiles = if (blockedIds.isNotEmpty()) {
            // Query profiles directly when blocked (public_profiles excludes blocked_users)
            supabase.select(
                table = "profiles",
                queryParams = mapOf(
                    "select" to "id,full_name,username,bio,avatar_url,cover_image_url,location,is_verified,is_online,last_seen_at,profile_visibility,created_at",
                    "id" to "in.(${blockedIds.joinToString(",")})"
                )
            ).map { SupabaseRowMapper.toUserProfile(it) }
        } else emptyList()

        return if (settingsRow != null) {
            LoadedUserSettings(
                privacy = SupabaseRowMapper.toPrivacyPrefs(settingsRow),
                notifications = SupabaseRowMapper.toNotificationPrefs(settingsRow),
                appearance = SupabaseRowMapper.toAppearancePrefs(settingsRow),
                blockedUserIds = blockedIds,
                blockedUsers = blockedProfiles
            )
        } else {
            LoadedUserSettings(
                blockedUserIds = blockedIds,
                blockedUsers = blockedProfiles
            )
        }
    }

    suspend fun savePrivacyPreferences(profileId: String, prefs: PrivacyPreferences) {
        supabase.insert(
            table = "user_settings",
            payload = mapOf(
                "user_id" to profileId,
                "last_seen_visibility" to prefs.lastSeenVisibility,
                "profile_visibility" to prefs.profilePhotoVisibility,
                "read_receipts_enabled" to prefs.readReceiptsEnabled,
                "allow_group_invites" to prefs.allowGroupInvites
            ),
            upsert = true,
            onConflict = "user_id"
        )
        supabase.patch(
            table = "profiles",
            filterParams = mapOf("id" to "eq.$profileId"),
            payload = mapOf("profile_visibility" to prefs.profilePhotoVisibility.lowercase())
        )
    }

    suspend fun saveNotificationPreferences(profileId: String, prefs: NotificationPreferences) {
        supabase.insert(
            table = "user_settings",
            payload = mapOf(
                "user_id" to profileId,
                "message_notifications" to prefs.messageNotifications,
                "call_notifications" to prefs.callNotifications,
                "news_notifications" to prefs.newsNotifications,
                "in_app_sounds" to prefs.inAppSounds
            ),
            upsert = true,
            onConflict = "user_id"
        )
    }

    suspend fun saveAppearancePreferences(profileId: String, prefs: AppearancePreferences) {
        supabase.insert(
            table = "user_settings",
            payload = mapOf(
                "user_id" to profileId,
                "theme" to if (prefs.darkMode) "dark" else "light",
                "language" to prefs.appLanguage
            ),
            upsert = true,
            onConflict = "user_id"
        )
    }

    suspend fun toggleBlockUser(currentProfileId: String, targetUserId: String, currentlyBlocked: Boolean) {
        if (currentlyBlocked) {
            supabase.delete(
                table = "blocked_users",
                filterParams = mapOf(
                    "blocker_id" to "eq.$currentProfileId",
                    "blocked_id" to "eq.$targetUserId"
                )
            )
        } else {
            supabase.insert(
                table = "blocked_users",
                payload = mapOf(
                    "blocker_id" to currentProfileId,
                    "blocked_id" to targetUserId
                ),
                upsert = true,
                onConflict = "blocker_id,blocked_id"
            )
        }
    }

    suspend fun submitReport(
        reporterId: String,
        targetType: String,
        targetId: String,
        reason: String,
        description: String? = null
    ) {
        val cleanReason = reason.trim()
        if (cleanReason.isEmpty()) {
            throw BackendException.ValidationException("Provide a reason for your report.")
        }
        supabase.insert(
            table = "reports",
            payload = mapOf(
                "reporter_id" to reporterId,
                "target_type" to targetType,
                "target_id" to targetId,
                "reason" to cleanReason,
                "description" to description?.trim()
            )
        )
    }

    suspend fun deleteAccount(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            supabase.ensureConfigured()
            val token = authService.getIdToken(forceRefresh = true)
                ?: throw BackendException.UnauthorizedException()
            val url = "${BackendConfig.supabaseUrl}/functions/v1/delete-account"
            val req = Request.Builder()
                .url(url)
                .post("{}".toRequestBody("application/json".toMediaType()))
                .addHeader("Authorization", "Bearer $token")
                .addHeader("apikey", BackendConfig.supabasePublishableKey)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val parsed = SupabaseJson.parseObject(body)
                    val msg = (parsed?.get("error") as? String)
                        ?: "Account deletion failed (${resp.code}). Ensure delete-account Edge Function is deployed."
                    throw BackendException.ServerException(msg)
                }
            }
            authService.signOut()
        }
    }
}

class LoyalChatBackend(
    appContext: Context
) {
    val authService: PhoneAuthController = FirebaseAuthService()

    val supabaseClient: SupabaseClient = SupabaseClient(
        accessTokenProvider = { forceRefresh -> authService.getIdToken(forceRefresh) }
    )

    val realtimeClient: SupabaseRealtimeClient = SupabaseRealtimeClient(
        accessTokenProvider = { forceRefresh -> authService.getIdToken(forceRefresh) }
    )

    val profileService = ProfileAndFollowService(supabaseClient)
    val chatService = ChatAndMessagingService(supabaseClient, realtimeClient, profileService)
    val groupService = GroupService(supabaseClient, profileService)
    val postService = PostAndCommentService(supabaseClient, realtimeClient, profileService)
    val discoveryService = NotificationAndDiscoveryService(
        supabaseClient, realtimeClient, profileService, groupService, postService
    )
    val uploadService = UploadService(appContext.applicationContext, supabaseClient)
    val settingsService = SettingsService(supabaseClient, profileService, authService)
    val localAppearanceStore = LocalAppearanceStore(appContext.applicationContext)
    val localAdminCredentialStore = LocalAdminCredentialStore(appContext.applicationContext)
    val localAdminStateStore = LocalAdminStateStore(appContext.applicationContext)
    val superAdminService = SuperAdminService(supabaseClient)
    val pushService = PushNotificationService(appContext.applicationContext, supabaseClient, authService)

    fun currentSession(): AuthUserSession? = authService.currentSession.value
}
