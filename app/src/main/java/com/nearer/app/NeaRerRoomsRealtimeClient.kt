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
 * Private Supabase Realtime channel for one selected public room.
 *
 * Persistent text remains in nearer_room_messages and is written through the
 * authenticated Rooms Edge Function. This socket only receives the database
 * Broadcast notification; it never treats client broadcasts as stored messages.
 */
internal class NeaRerRoomsRealtimeClient(
    private val scope: CoroutineScope,
    private val onMessage: (JSONObject) -> Unit,
    private val onStatus: (String) -> Unit
) {
    private val http = OkHttpClient.Builder().build()
    private val refs = AtomicInteger(1)
    private val reconnectDelays = listOf(1_000L, 2_000L, 5_000L, 10_000L)

    @Volatile private var socket: WebSocket? = null
    @Volatile private var closed = false
    @Volatile private var generation = 0
    private var reconnectAttempt = 0
    private var reconnectJob: Job? = null
    private var heartbeatJob: Job? = null
    private var roomTopic = ""

    fun connect(roomId: String) {
        if (roomId.isBlank()) {
            onStatus("Room identifier is missing.")
            return
        }
        roomTopic = "realtime:nearer-room:$roomId"
        closed = false
        onStatus("Connecting to live room updates…")
        openConnection()
    }

    private fun openConnection() {
        if (closed) return
        val attemptGeneration = ++generation
        scope.launch {
            try {
                val credentials = NeaRerOnlineApi.roomsRealtimeCredentials()
                if (closed || attemptGeneration != generation) return@launch
                val request = Request.Builder().url(credentials.websocketUrl).build()
                socket = http.newWebSocket(request, object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        if (closed || attemptGeneration != generation) {
                            webSocket.close(1000, "Room changed")
                            return
                        }
                        socket = webSocket
                        refs.set(1)
                        val join = JSONObject()
                            .put("topic", roomTopic)
                            .put("event", "phx_join")
                            .put("payload", JSONObject()
                                .put("config", JSONObject()
                                    .put("broadcast", JSONObject().put("ack", false).put("self", false))
                                    .put("presence", JSONObject().put("enabled", false))
                                    .put("private", true))
                                .put("access_token", credentials.accessToken))
                            .put("ref", "1")
                            .put("join_ref", "1")
                        if (!webSocket.send(join.toString())) {
                            onStatus("Live updates are reconnecting…")
                            scheduleReconnect()
                        }
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        if (closed || attemptGeneration != generation) return
                        val frame = runCatching { JSONObject(text) }.getOrNull() ?: return
                        when (frame.optString("event")) {
                            "phx_reply" -> {
                                val payload = frame.optJSONObject("payload") ?: return
                                if (payload.optString("status") == "ok") {
                                    reconnectAttempt = 0
                                    onStatus("Connected")
                                    startHeartbeat(attemptGeneration)
                                } else {
                                    val response = payload.optJSONObject("response")
                                    val reason = response?.optString("reason").orEmpty()
                                    onStatus(reason.ifBlank { "Live room access was rejected." })
                                    if (reason.contains("Unauthorized", true) || reason.contains("MalformedJWT", true)) {
                                        close()
                                    } else {
                                        scheduleReconnect()
                                    }
                                }
                            }
                            "broadcast" -> {
                                val payload = frame.optJSONObject("payload") ?: return
                                if (payload.optString("event") == "message_created") {
                                    payload.optJSONObject("payload")?.let(onMessage)
                                }
                            }
                            "system", "phx_error", "phx_close" -> {
                                val payload = frame.optJSONObject("payload")
                                val detail = payload?.optString("message").orEmpty()
                                onStatus(detail.ifBlank { "Live updates reconnecting…" })
                                stopHeartbeat()
                                scheduleReconnect()
                            }
                        }
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        if (attemptGeneration != generation || closed) return
                        stopHeartbeat()
                        onStatus("Live updates disconnected. Reconnecting…")
                        scheduleReconnect()
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        if (attemptGeneration != generation || closed) return
                        stopHeartbeat()
                        onStatus("Live updates unavailable. Reconnecting…")
                        scheduleReconnect()
                    }
                })
            } catch (_: Exception) {
                if (!closed && attemptGeneration == generation) {
                    onStatus("Live updates unavailable. Reconnecting…")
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
                val frame = JSONObject()
                    .put("topic", "phoenix")
                    .put("event", "heartbeat")
                    .put("payload", JSONObject())
                    .put("ref", refs.incrementAndGet().toString())
                if (socket?.send(frame.toString()) != true) {
                    scheduleReconnect()
                    break
                }
            }
        }
    }

    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }

    private fun scheduleReconnect() {
        if (closed || reconnectJob?.isActive == true) return
        stopHeartbeat()
        val wait = reconnectDelays[reconnectAttempt.coerceAtMost(reconnectDelays.lastIndex)]
        reconnectAttempt = (reconnectAttempt + 1).coerceAtMost(reconnectDelays.lastIndex)
        reconnectJob = scope.launch {
            delay(wait)
            reconnectJob = null
            if (!closed) openConnection()
        }
    }

    fun close() {
        closed = true
        generation++
        reconnectJob?.cancel()
        reconnectJob = null
        stopHeartbeat()
        socket?.close(1000, "Left NeaRer room")
        socket = null
        http.dispatcher.executorService.shutdown()
        http.connectionPool.evictAll()
        onStatus("Disconnected")
    }
}
