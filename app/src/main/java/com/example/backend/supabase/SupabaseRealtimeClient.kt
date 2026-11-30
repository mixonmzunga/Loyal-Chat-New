package com.example.backend.supabase

import com.example.config.BackendConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

enum class RealtimeConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING
}

data class PostgresChangeFilter(
    val event: String = "*",
    val schema: String = "public",
    val table: String,
    val filter: String? = null
)

data class RealtimeDbEvent(
    val table: String,
    val eventType: String,
    val record: Map<String, Any?>,
    val oldRecord: Map<String, Any?>
)

class SupabaseRealtimeClient(
    private val urlProvider: () -> String = { BackendConfig.supabaseUrl },
    private val keyProvider: () -> String = { BackendConfig.supabasePublishableKey },
    private val isConfiguredProvider: () -> Boolean = { BackendConfig.isSupabaseConfigured },
    private val accessTokenProvider: suspend (forceRefresh: Boolean) -> String?,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
) {
    private val refCounter = AtomicInteger(1)
    private val _connectionState = MutableStateFlow(RealtimeConnectionState.DISCONNECTED)
    val connectionState: StateFlow<RealtimeConnectionState> = _connectionState.asStateFlow()

    fun subscribePostgresChanges(
        channelTopic: String,
        changes: List<PostgresChangeFilter>,
        onReconnected: suspend () -> Unit = {}
    ): Flow<RealtimeDbEvent> = callbackFlow {
        if (!isConfiguredProvider()) {
            _connectionState.value = RealtimeConnectionState.DISCONNECTED
            awaitClose { }
            return@callbackFlow
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val closedByCaller = AtomicBoolean(false)
        var currentSocket: WebSocket? = null
        var heartbeatJob: Job? = null
        var hasConnectedOnce = false

        suspend fun connectWithBackoff() {
            var attempt = 0
            while (!closedByCaller.get()) {
                val token = accessTokenProvider(attempt > 0)
                if (token.isNullOrBlank()) {
                    _connectionState.value = RealtimeConnectionState.DISCONNECTED
                    delay(5_000L)
                    continue
                }

                _connectionState.value = if (hasConnectedOnce) {
                    RealtimeConnectionState.RECONNECTING
                } else {
                    RealtimeConnectionState.CONNECTING
                }

                val wsUrl = BackendConfig.realtimeWebSocketUrl(urlProvider(), keyProvider())
                val request = Request.Builder().url(wsUrl).build()

                val disconnectedSignal = kotlinx.coroutines.CompletableDeferred<Unit>()

                val socket = client.newWebSocket(request, object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        attempt = 0
                        val wasReconnect = hasConnectedOnce
                        hasConnectedOnce = true
                        _connectionState.value = RealtimeConnectionState.CONNECTED

                        // Join Supabase Realtime channel with Firebase JWT and postgres_changes bindings
                        val joinRef = refCounter.getAndIncrement().toString()
                        val bindings = changes.map { ch ->
                            buildMap<String, Any?> {
                                put("event", ch.event)
                                put("schema", ch.schema)
                                put("table", ch.table)
                                if (!ch.filter.isNullOrBlank()) put("filter", ch.filter)
                            }
                        }
                        val joinMsg = mapOf(
                            "topic" to channelTopic,
                            "event" to "phx_join",
                            "payload" to mapOf(
                                "config" to mapOf(
                                    "broadcast" to mapOf("self" to false),
                                    "presence" to mapOf("key" to ""),
                                    "postgres_changes" to bindings
                                ),
                                "access_token" to token
                            ),
                            "ref" to joinRef
                        )
                        webSocket.send(SupabaseJson.toJson(joinMsg))

                        heartbeatJob?.cancel()
                        heartbeatJob = scope.launch {
                            while (!closedByCaller.get()) {
                                delay(25_000L)
                                val hb = mapOf(
                                    "topic" to "phoenix",
                                    "event" to "heartbeat",
                                    "payload" to emptyMap<String, Any>(),
                                    "ref" to refCounter.getAndIncrement().toString()
                                )
                                webSocket.send(SupabaseJson.toJson(hb))
                            }
                        }

                        if (wasReconnect) {
                            scope.launch { runCatching { onReconnected() } }
                        }
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        val envelope = SupabaseJson.parseObject(text) ?: return
                        val event = envelope["event"] as? String ?: return
                        if (event != "postgres_changes") return

                        @Suppress("UNCHECKED_CAST")
                        val payload = envelope["payload"] as? Map<String, Any?> ?: return
                        @Suppress("UNCHECKED_CAST")
                        val data = (payload["data"] as? Map<String, Any?>) ?: payload

                        val table = data["table"] as? String ?: return
                        val eventType = data["type"] as? String ?: "*"
                        @Suppress("UNCHECKED_CAST")
                        val record = (data["record"] as? Map<String, Any?>).orEmpty()
                        @Suppress("UNCHECKED_CAST")
                        val oldRecord = (data["old_record"] as? Map<String, Any?>).orEmpty()

                        trySend(
                            RealtimeDbEvent(
                                table = table,
                                eventType = eventType,
                                record = record,
                                oldRecord = oldRecord
                            )
                        )
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        heartbeatJob?.cancel()
                        if (!disconnectedSignal.isCompleted) disconnectedSignal.complete(Unit)
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        heartbeatJob?.cancel()
                        if (!disconnectedSignal.isCompleted) disconnectedSignal.complete(Unit)
                    }
                })
                currentSocket = socket
                disconnectedSignal.await()

                if (!closedByCaller.get()) {
                    _connectionState.value = RealtimeConnectionState.RECONNECTING
                    val backoffMs = (1000L * (1L shl attempt.coerceAtMost(4))).coerceAtMost(16_000L)
                    attempt += 1
                    delay(backoffMs)
                }
            }
        }

        val runner = scope.launch { connectWithBackoff() }

        awaitClose {
            closedByCaller.set(true)
            heartbeatJob?.cancel()
            currentSocket?.let { sock ->
                runCatching {
                    val leaveMsg = mapOf(
                        "topic" to channelTopic,
                        "event" to "phx_leave",
                        "payload" to emptyMap<String, Any>(),
                        "ref" to refCounter.getAndIncrement().toString()
                    )
                    sock.send(SupabaseJson.toJson(leaveMsg))
                    sock.close(1000, "Unsubscribed")
                }
            }
            runner.cancel()
            _connectionState.value = RealtimeConnectionState.DISCONNECTED
        }
    }
}
