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

data class RealtimeBroadcastEvent(
    val topic: String,
    val event: String,
    val payload: Map<String, Any?>
)

class RealtimeBroadcastSession internal constructor(
    private val topic: String,
    private val urlProvider: () -> String,
    private val keyProvider: () -> String,
    private val accessTokenProvider: suspend (forceRefresh: Boolean) -> String?,
    private val client: OkHttpClient,
    private val refCounter: AtomicInteger
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val closed = AtomicBoolean(false)
    private val _isJoined = MutableStateFlow(false)
    val isJoined: StateFlow<Boolean> = _isJoined.asStateFlow()

    private val _events = kotlinx.coroutines.flow.MutableSharedFlow<RealtimeBroadcastEvent>(
        extraBufferCapacity = 64
    )
    val events: Flow<RealtimeBroadcastEvent> = _events

    @Volatile
    private var socket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var runnerJob: Job? = null

    fun start() {
        if (runnerJob != null) return
        runnerJob = scope.launch {
            var attempt = 0
            while (!closed.get()) {
                val token = accessTokenProvider(attempt > 0)
                if (token.isNullOrBlank()) {
                    delay(3_000L)
                    continue
                }
                val wsUrl = BackendConfig.realtimeWebSocketUrl(urlProvider(), keyProvider())
                val request = Request.Builder().url(wsUrl).build()
                val disconnected = kotlinx.coroutines.CompletableDeferred<Unit>()

                val ws = client.newWebSocket(request, object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        attempt = 0
                        val joinMsg = mapOf(
                            "topic" to topic,
                            "event" to "phx_join",
                            "payload" to mapOf(
                                "config" to mapOf(
                                    "broadcast" to mapOf("self" to false, "ack" to false),
                                    "presence" to mapOf("key" to "")
                                ),
                                "access_token" to token
                            ),
                            "ref" to refCounter.getAndIncrement().toString()
                        )
                        webSocket.send(SupabaseJson.toJson(joinMsg))
                        _isJoined.value = true

                        heartbeatJob?.cancel()
                        heartbeatJob = scope.launch {
                            while (!closed.get()) {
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
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        val envelope = SupabaseJson.parseObject(text) ?: return
                        val event = envelope["event"] as? String ?: return
                        if (event != "broadcast") return
                        @Suppress("UNCHECKED_CAST")
                        val payload = envelope["payload"] as? Map<String, Any?> ?: return
                        val innerEvent = (payload["event"] as? String) ?: return
                        @Suppress("UNCHECKED_CAST")
                        val innerPayload = (payload["payload"] as? Map<String, Any?>).orEmpty()
                        _events.tryEmit(RealtimeBroadcastEvent(topic = topic, event = innerEvent, payload = innerPayload))
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        _isJoined.value = false
                        heartbeatJob?.cancel()
                        if (!disconnected.isCompleted) disconnected.complete(Unit)
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        _isJoined.value = false
                        heartbeatJob?.cancel()
                        if (!disconnected.isCompleted) disconnected.complete(Unit)
                    }
                })
                socket = ws
                disconnected.await()
                if (!closed.get()) {
                    val backoff = (600L * (1L shl attempt.coerceAtMost(4))).coerceAtMost(8_000L)
                    attempt++
                    delay(backoff)
                }
            }
        }
    }

    fun send(event: String, payload: Map<String, Any?>): Boolean {
        val ws = socket ?: return false
        if (!_isJoined.value || closed.get()) return false
        if (ws.queueSize() > 196_608L) return false
        val msg = mapOf(
            "topic" to topic,
            "event" to "broadcast",
            "payload" to mapOf(
                "type" to "broadcast",
                "event" to event,
                "payload" to payload
            ),
            "ref" to refCounter.getAndIncrement().toString()
        )
        return runCatching { ws.send(SupabaseJson.toJson(msg)) }.getOrDefault(false)
    }

    fun close() {
        closed.set(true)
        _isJoined.value = false
        heartbeatJob?.cancel()
        socket?.let { ws ->
            runCatching {
                ws.send(
                    SupabaseJson.toJson(
                        mapOf(
                            "topic" to topic,
                            "event" to "phx_leave",
                            "payload" to emptyMap<String, Any>(),
                            "ref" to refCounter.getAndIncrement().toString()
                        )
                    )
                )
                ws.close(1000, "Call ended")
            }
        }
        socket = null
        runnerJob?.cancel()
    }
}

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

    fun openBroadcastSession(channelTopic: String): RealtimeBroadcastSession {
        val session = RealtimeBroadcastSession(
            topic = channelTopic,
            urlProvider = urlProvider,
            keyProvider = keyProvider,
            accessTokenProvider = accessTokenProvider,
            client = client,
            refCounter = refCounter
        )
        session.start()
        return session
    }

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
