package com.nearer.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger

/**
 * Authenticated private Broadcast subscription for a single chat or member inbox.
 * Broadcasts are wake-up signals only; canonical message history always comes
 * from the authenticated chat API.
 */
internal class NeaRerChatRealtimeClient(
    private val scope: CoroutineScope,
    private val topic: String,
    private val credentialsProvider: suspend () -> NeaRerOnlineApi.ChatRealtimeCredentials,
    private val expectedId: String,
    private val inboxTopic: Boolean,
    private val onMessage: (JSONObject) -> Unit,
    private val onConnected: () -> Unit,
    private val onStatus: (String) -> Unit
) {
    private val http = OkHttpClient.Builder().build()
    private val refs = AtomicInteger(1)
    private val reconnectDelays = listOf(1_000L, 2_000L, 5_000L, 10_000L, 30_000L, 60_000L)

    @Volatile private var socket: WebSocket? = null
    @Volatile private var closed = false
    @Volatile private var generation = 0
    private var reconnectAttempt = 0
    private var reconnectJob: Job? = null
    private var heartbeatJob: Job? = null
    private var joinTimeoutJob: Job? = null

    fun connect() {
        if (topic.isBlank() || expectedId.isBlank()) {
            onStatus("Live updates unavailable")
            return
        }
        closed = false
        onStatus("Connecting")
        openConnection()
    }

    private fun openConnection() {
        if (closed) return
        val attemptGeneration = ++generation
        scope.launch {
            try {
                val credentials = credentialsProvider()
                if (closed || attemptGeneration != generation) return@launch
                val request = Request.Builder().url(credentials.websocketUrl).build()
                socket = http.newWebSocket(request, object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        if (closed || attemptGeneration != generation) {
                            webSocket.close(1000, "Chat screen changed")
                            return
                        }
                        socket = webSocket
                        refs.set(1)
                        joinTimeoutJob?.cancel()
                        joinTimeoutJob = scope.launch {
                            delay(15_000L)
                            if (!closed && attemptGeneration == generation && heartbeatJob == null) {
                                onStatus("Reconnecting")
                                scheduleReconnect()
                            }
                        }
                        val join = NeaRerChatRealtimeProtocol.joinFrame(
                            topic = "realtime:$topic",
                            accessToken = credentials.accessToken
                        )
                        if (!webSocket.send(join.toString())) {
                            onStatus("Reconnecting")
                            scheduleReconnect()
                        }
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        if (closed || attemptGeneration != generation) return
                        val frame = runCatching { JSONObject(text) }.getOrNull() ?: return
                        when {
                            NeaRerChatRealtimeProtocol.isJoinAccepted(frame) -> {
                                joinTimeoutJob?.cancel()
                                joinTimeoutJob = null
                                reconnectAttempt = 0
                                onStatus("Connected")
                                onConnected()
                                startHeartbeat(attemptGeneration)
                            }
                            NeaRerChatRealtimeProtocol.isJoinRejected(frame) -> {
                                onStatus("Reconnecting")
                                scheduleReconnect()
                            }
                            frame.optString("event") == "broadcast" -> {
                                NeaRerChatRealtimeProtocol.messageCreatedPayload(
                                    frame, expectedId, inboxTopic
                                )?.let(onMessage)
                            }
                            frame.optString("event") == "system" -> {
                                val status = frame.optJSONObject("payload")?.optString("status").orEmpty()
                                if (status.equals("error", true) || status.equals("timeout", true)) {
                                    onStatus("Reconnecting")
                                    stopHeartbeat()
                                    scheduleReconnect()
                                }
                            }
                            frame.optString("event") in setOf("phx_error", "phx_close") -> {
                                onStatus("Reconnecting")
                                stopHeartbeat()
                                scheduleReconnect()
                            }
                        }
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        if (attemptGeneration != generation || closed) return
                        stopHeartbeat()
                        onStatus("Reconnecting")
                        scheduleReconnect()
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        if (attemptGeneration != generation || closed) return
                        stopHeartbeat()
                        onStatus("Reconnecting")
                        scheduleReconnect()
                    }
                })
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (!closed && attemptGeneration == generation) {
                    onStatus("Reconnecting")
                    scheduleReconnect()
                }
            }
        }
    }

    private fun startHeartbeat(attemptGeneration: Int) {
        stopHeartbeat()
        heartbeatJob = scope.launch {
            while (isActive && !closed && attemptGeneration == generation) {
                delay(20_000L)
                if (socket?.send(
                        NeaRerChatRealtimeProtocol.heartbeatFrame(refs.incrementAndGet()).toString()
                    ) != true
                ) {
                    scheduleReconnect()
                    break
                }
            }
        }
    }

    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        joinTimeoutJob?.cancel()
        joinTimeoutJob = null
    }

    @Synchronized
    private fun scheduleReconnect() {
        if (closed || reconnectJob?.isActive == true) return
        stopHeartbeat()
        socket?.close(1000, "Rejoining private chat channel")
        socket = null
        val wait = reconnectDelays[reconnectAttempt.coerceAtMost(reconnectDelays.lastIndex)]
        reconnectAttempt = (reconnectAttempt + 1).coerceAtMost(reconnectDelays.lastIndex)
        reconnectJob = scope.launch {
            delay(wait)
            reconnectJob = null
            if (!closed) openConnection()
        }
    }

    @Synchronized
    fun close() {
        if (closed) return
        closed = true
        generation++
        reconnectJob?.cancel()
        reconnectJob = null
        stopHeartbeat()
        socket?.close(1000, "Left private chat channel")
        socket = null
        http.dispatcher.cancelAll()
        http.connectionPool.evictAll()
        http.dispatcher.executorService.shutdown()
    }
}
