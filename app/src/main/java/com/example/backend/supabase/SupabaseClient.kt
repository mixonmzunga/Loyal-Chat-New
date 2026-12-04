package com.example.backend.supabase

import com.example.backend.BackendException
import com.example.backend.validation.InputValidators
import com.example.backend.validation.StorageBucket
import com.example.backend.validation.ValidationResult
import com.example.config.BackendConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

data class HttpResponseData(
    val code: Int,
    val body: String
)

interface HttpTransport {
    suspend fun execute(
        method: String,
        url: String,
        headers: Map<String, String>,
        bodyBytes: ByteArray? = null,
        contentType: String? = null,
        onUploadProgress: ((Float) -> Unit)? = null
    ): HttpResponseData
}

class OkHttpTransport(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .build()
) : HttpTransport {
    override suspend fun execute(
        method: String,
        url: String,
        headers: Map<String, String>,
        bodyBytes: ByteArray?,
        contentType: String?,
        onUploadProgress: ((Float) -> Unit)?
    ): HttpResponseData = withContext(Dispatchers.IO) {
        val reqBody: RequestBody? = when {
            bodyBytes != null && onUploadProgress != null -> ProgressRequestBody(
                bytes = bodyBytes,
                mediaType = (contentType ?: "application/octet-stream").toMediaType(),
                onProgress = onUploadProgress
            )
            bodyBytes != null -> bodyBytes.toRequestBody((contentType ?: "application/json").toMediaType())
            method.equals("POST", ignoreCase = true) ||
                method.equals("PUT", ignoreCase = true) ||
                method.equals("PATCH", ignoreCase = true) -> ByteArray(0).toRequestBody(null)
            else -> null
        }

        val builder = Request.Builder().url(url).method(method, reqBody)
        headers.forEach { (k, v) -> builder.header(k, v) }

        client.newCall(builder.build()).execute().use { resp ->
            HttpResponseData(
                code = resp.code,
                body = resp.body?.string().orEmpty()
            )
        }
    }

    private class ProgressRequestBody(
        private val bytes: ByteArray,
        private val mediaType: okhttp3.MediaType,
        private val onProgress: (Float) -> Unit
    ) : RequestBody() {
        override fun contentType() = mediaType
        override fun contentLength() = bytes.size.toLong()
        override fun writeTo(sink: BufferedSink) {
            val total = bytes.size.coerceAtLeast(1)
            var offset = 0
            var lastReported = -1f
            val chunkSize = 32_768
            while (offset < bytes.size) {
                val count = minOf(chunkSize, bytes.size - offset)
                sink.write(bytes, offset, count)
                offset += count
                val progress = (offset.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                if (progress - lastReported >= 0.02f || offset >= bytes.size) {
                    lastReported = progress
                    onProgress(progress)
                }
            }
        }
    }
}

object SupabaseJson {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val mapType = Types.newParameterizedType(
        Map::class.java,
        String::class.java,
        Any::class.java
    )
    private val listOfMapType = Types.newParameterizedType(
        List::class.java,
        mapType
    )

    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)
    private val listAdapter = moshi.adapter<List<Map<String, Any?>>>(listOfMapType)
    private val anyListAdapter = moshi.adapter<List<Any?>>(
        Types.newParameterizedType(List::class.java, Any::class.java)
    )

    fun toJson(value: Any?): String = when (value) {
        is Map<*, *> -> {
            @Suppress("UNCHECKED_CAST")
            mapAdapter.toJson(value as Map<String, Any?>)
        }
        is List<*> -> {
            @Suppress("UNCHECKED_CAST")
            anyListAdapter.toJson(value as List<Any?>)
        }
        else -> moshi.adapter(Any::class.java).toJson(value)
    }

    fun parseObject(json: String): Map<String, Any?>? {
        val clean = json.trim()
        if (clean.isEmpty() || clean == "null") return null
        return mapAdapter.fromJson(clean)
    }

    fun parseObjectList(json: String): List<Map<String, Any?>> {
        val clean = json.trim()
        if (clean.isEmpty() || clean == "null") return emptyList()
        if (clean.startsWith("{")) {
            val single = parseObject(clean) ?: return emptyList()
            return listOf(single)
        }
        return listAdapter.fromJson(clean).orEmpty()
    }
}

class SupabaseClient(
    private val urlProvider: () -> String = { BackendConfig.supabaseUrl },
    private val keyProvider: () -> String = { BackendConfig.supabasePublishableKey },
    private val isConfiguredProvider: () -> Boolean = { BackendConfig.isSupabaseConfigured },
    private val accessTokenProvider: suspend (forceRefresh: Boolean) -> String?,
    private val transport: HttpTransport = OkHttpTransport()
) {
    fun ensureConfigured() {
        if (!isConfiguredProvider()) {
            throw BackendException.NotConfiguredException()
        }
    }

    suspend fun select(
        table: String,
        queryParams: Map<String, String> = emptyMap(),
        requireAuth: Boolean = true
    ): List<Map<String, Any?>> {
        val url = buildRestUrl(table, queryParams)
        val response = executeAuthenticated(
            method = "GET",
            url = url,
            requireAuth = requireAuth,
            extraHeaders = mapOf("Accept" to "application/json")
        )
        return SupabaseJson.parseObjectList(response.body)
    }

    suspend fun insert(
        table: String,
        payload: Map<String, Any?>,
        upsert: Boolean = false,
        onConflict: String? = null,
        returnRepresentation: Boolean = true
    ): List<Map<String, Any?>> {
        val params = if (onConflict != null) mapOf("on_conflict" to onConflict) else emptyMap()
        val returnHeader = if (returnRepresentation) "return=representation" else "return=minimal"
        val prefer = if (upsert) {
            "resolution=merge-duplicates,$returnHeader"
        } else {
            returnHeader
        }
        val response = executeAuthenticated(
            method = "POST",
            url = buildRestUrl(table, params),
            requireAuth = true,
            extraHeaders = mapOf(
                "Content-Type" to "application/json",
                "Prefer" to prefer
            ),
            bodyBytes = SupabaseJson.toJson(payload).toByteArray(Charsets.UTF_8),
            contentType = "application/json"
        )
        if (response.body.isBlank()) return emptyList()
        return SupabaseJson.parseObjectList(response.body)
    }

    suspend fun patch(
        table: String,
        filterParams: Map<String, String>,
        payload: Map<String, Any?>,
        returnRepresentation: Boolean = true
    ): List<Map<String, Any?>> {
        val response = executeAuthenticated(
            method = "PATCH",
            url = buildRestUrl(table, filterParams),
            requireAuth = true,
            extraHeaders = mapOf(
                "Content-Type" to "application/json",
                "Prefer" to if (returnRepresentation) "return=representation" else "return=minimal"
            ),
            bodyBytes = SupabaseJson.toJson(payload).toByteArray(Charsets.UTF_8),
            contentType = "application/json"
        )
        return if (returnRepresentation) SupabaseJson.parseObjectList(response.body) else emptyList()
    }

    suspend fun delete(
        table: String,
        filterParams: Map<String, String>
    ) {
        executeAuthenticated(
            method = "DELETE",
            url = buildRestUrl(table, filterParams),
            requireAuth = true
        )
    }

    suspend fun rpc(
        functionName: String,
        args: Map<String, Any?> = emptyMap()
    ): String {
        val url = "${urlProvider().trimEnd('/')}/rest/v1/rpc/$functionName"
        val response = executeAuthenticated(
            method = "POST",
            url = url,
            requireAuth = true,
            extraHeaders = mapOf("Content-Type" to "application/json"),
            bodyBytes = SupabaseJson.toJson(args).toByteArray(Charsets.UTF_8),
            contentType = "application/json"
        )
        return response.body
    }

    suspend fun uploadStorage(
        bucket: StorageBucket,
        objectPath: String,
        bytes: ByteArray,
        mimeType: String,
        upsert: Boolean = true,
        onProgress: (Float) -> Unit = {}
    ): String {
        when (val validation = InputValidators.validateUpload(bucket, mimeType, bytes.size.toLong())) {
            is ValidationResult.Invalid -> throw BackendException.ValidationException(validation.message)
            is ValidationResult.Valid -> Unit
        }

        val cleanPath = objectPath.trimStart('/')
        val url = "${urlProvider().trimEnd('/')}/storage/v1/object/${bucket.id}/$cleanPath"
        try {
            executeAuthenticated(
                method = "POST",
                url = url,
                requireAuth = true,
                extraHeaders = mapOf(
                    "Content-Type" to mimeType,
                    "x-upsert" to upsert.toString()
                ),
                bodyBytes = bytes,
                contentType = mimeType,
                onUploadProgress = onProgress
            )
        } catch (ex: BackendException) {
            throw BackendException.UploadFailedException(ex.message)
        }

        return if (bucket.isPublic) {
            publicStorageUrl(bucket, cleanPath)
        } else {
            // For private buckets (chat-attachments), return canonical bucket-relative path
            // and fetch signed URLs on demand.
            "${bucket.id}/$cleanPath"
        }
    }

    suspend fun createSignedUrl(
        bucket: StorageBucket,
        objectPath: String,
        expiresInSeconds: Int = 3600
    ): String {
        val cleanPath = objectPath.removePrefix("${bucket.id}/").trimStart('/')
        val url = "${urlProvider().trimEnd('/')}/storage/v1/object/sign/${bucket.id}/$cleanPath"
        val response = executeAuthenticated(
            method = "POST",
            url = url,
            requireAuth = true,
            extraHeaders = mapOf("Content-Type" to "application/json"),
            bodyBytes = SupabaseJson.toJson(mapOf("expiresIn" to expiresInSeconds)).toByteArray(Charsets.UTF_8),
            contentType = "application/json"
        )
        val parsed = SupabaseJson.parseObject(response.body)
        val signedPath = (parsed?.get("signedURL") as? String)
            ?: (parsed?.get("signedUrl") as? String)
            ?: throw BackendException.ServerException("Signed URL not returned by storage.")
        return if (signedPath.startsWith("http")) {
            signedPath
        } else {
            "${urlProvider().trimEnd('/')}/storage/v1${if (signedPath.startsWith("/")) signedPath else "/$signedPath"}"
        }
    }

    suspend fun deleteStorageObject(bucket: StorageBucket, objectPath: String) {
        val cleanPath = objectPath.removePrefix("${bucket.id}/").trimStart('/')
        val url = "${urlProvider().trimEnd('/')}/storage/v1/object/${bucket.id}/$cleanPath"
        executeAuthenticated(method = "DELETE", url = url, requireAuth = true)
    }

    fun publicStorageUrl(bucket: StorageBucket, objectPath: String): String {
        val cleanPath = objectPath.removePrefix("${bucket.id}/").trimStart('/')
        return "${urlProvider().trimEnd('/')}/storage/v1/object/public/${bucket.id}/$cleanPath"
    }

    private fun buildRestUrl(table: String, params: Map<String, String>): String {
        val base = "${urlProvider().trimEnd('/')}/rest/v1/$table"
        val httpBuilder = base.toHttpUrlOrNull()?.newBuilder()
            ?: throw BackendException.NotConfiguredException("Invalid SUPABASE_URL configured.")
        params.forEach { (k, v) -> httpBuilder.addQueryParameter(k, v) }
        return httpBuilder.build().toString()
    }

    private suspend fun executeAuthenticated(
        method: String,
        url: String,
        requireAuth: Boolean,
        extraHeaders: Map<String, String> = emptyMap(),
        bodyBytes: ByteArray? = null,
        contentType: String? = null,
        onUploadProgress: ((Float) -> Unit)? = null
    ): HttpResponseData {
        ensureConfigured()

        suspend fun attempt(forceRefresh: Boolean): HttpResponseData {
            val token = accessTokenProvider(forceRefresh)
            if (requireAuth && token.isNullOrBlank()) {
                throw BackendException.UnauthorizedException()
            }
            val headers = buildMap {
                put("apikey", keyProvider())
                if (!token.isNullOrBlank()) {
                    put("Authorization", "Bearer $token")
                }
                putAll(extraHeaders)
            }
            return try {
                transport.execute(method, url, headers, bodyBytes, contentType, onUploadProgress)
            } catch (_: SocketTimeoutException) {
                throw BackendException.NetworkUnavailableException(
                    "Upload timed out. Check your internet connection or try a smaller file."
                )
            } catch (_: IOException) {
                throw BackendException.NetworkUnavailableException()
            }
        }

        var response = attempt(forceRefresh = false)
        if (response.code == 401 && requireAuth) {
            response = attempt(forceRefresh = true)
        }

        if (response.code in 200..299) {
            return response
        }

        throw mapHttpError(response.code, response.body)
    }

    private fun mapHttpError(code: Int, rawBody: String): BackendException {
        val errObj = runCatching { SupabaseJson.parseObject(rawBody) }.getOrNull()
        val pgCode = errObj?.get("code") as? String
        val msg = (errObj?.get("message") as? String)
            ?: (errObj?.get("error") as? String)
            ?: rawBody.take(180)

        return when {
            code == 401 -> BackendException.UnauthorizedException()
            code == 403 || pgCode == "42501" ->
                BackendException.PermissionDeniedException(msg.ifBlank { "Permission denied by security policy." })
            code == 404 && (
                pgCode == "PGRST205" ||
                    pgCode == "PGRST202" ||
                    msg.contains("schema cache", ignoreCase = true) ||
                    msg.contains("Could not find the table", ignoreCase = true) ||
                    msg.contains("Could not find the function", ignoreCase = true)
                ) ->
                BackendException.NotConfiguredException(
                    "Supabase database tables or functions are not installed yet (${pgCode ?: "404"}). Run the 3 SQL migration files in supabase/migrations/ inside your Supabase SQL Editor."
                )
            code == 404 ->
                BackendException.NotFoundException(
                    msg.ifBlank { "The requested item was not found or was deleted." }
                )
            code == 409 || pgCode == "23505" -> {
                val friendly = when {
                    msg.contains("username", ignoreCase = true) -> "That username is already taken."
                    msg.contains("phone", ignoreCase = true) -> "An account with this phone number already exists."
                    else -> "This action has already been recorded."
                }
                BackendException.ConflictException(friendly)
            }
            code == 413 ->
                BackendException.ValidationException(
                    msg.ifBlank { "Selected file is too large for storage limits." }
                )
            code == 415 ->
                BackendException.ValidationException(
                    msg.ifBlank { "Selected file format is not supported by storage." }
                )
            pgCode == "23514" || pgCode == "22P02" || code == 400 || code == 422 ->
                BackendException.ValidationException(msg.ifBlank { "Invalid request data." })
            else -> BackendException.ServerException(msg.ifBlank { "Server error ($code)." })
        }
    }
}
