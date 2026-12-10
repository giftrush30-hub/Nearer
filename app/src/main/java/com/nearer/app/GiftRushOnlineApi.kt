package com.nearer.app

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Online bridge to the existing GiftRush application API.
 *
 * The Android app never receives a Supabase service-role key. All privileged
 * storage/database operations stay behind GiftRush's authenticated server.
 */
internal object GiftRushOnlineApi {
    const val BASE_URL = "https://giftrushglobal.vercel.app"
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val MAX_UPLOAD_BYTES = GiftRushVoiceUploadPolicy.MAX_UPLOAD_BYTES

    data class OnlineAccount(
        val accessToken: String,
        val userId: String,
        val displayName: String,
        val username: String
    )

    data class UploadedVoiceNote(
        val url: String,
        val storagePath: String,
        val mimeType: String,
        val byteCount: Long
    )

    suspend fun login(emailOrUsername: String, password: String): OnlineAccount =
        withContext(Dispatchers.IO) {
            val cleanIdentity = emailOrUsername.trim()
            require(cleanIdentity.isNotBlank()) { "Enter your GiftRush email or username." }
            require(password.isNotBlank()) { "Enter your GiftRush password." }
            val response = request(
                path = "/api/auth/login",
                method = "POST",
                body = JSONObject()
                    .put("emailOrUsername", cleanIdentity)
                    .put("password", password)
            )
            val token = response.optString("token").trim()
            val user = response.optJSONObject("user")
            require(token.isNotBlank() && user != null) {
                "GiftRush did not return a valid account session."
            }
            val userId = user.optString("id").trim()
            require(userId.isNotBlank()) { "The connected account has no valid member ID." }
            OnlineAccount(
                accessToken = token,
                userId = userId,
                displayName = user.optString("fullName", user.optString("full_name", "NeaRer member")),
                username = user.optString("username")
            )
        }

    suspend fun getMyAccount(accessToken: String): JSONObject =
        withContext(Dispatchers.IO) {
            request("/api/auth/me", "GET", token = accessToken)
        }

    suspend fun getOnlineContacts(accessToken: String, query: String = ""): JSONObject =
        withContext(Dispatchers.IO) {
            val suffix = query.trim().takeIf { it.isNotEmpty() }
                ?.let { "?q=" + java.net.URLEncoder.encode(it, "UTF-8") } ?: ""
            request("/api/chat/contacts$suffix", "GET", token = accessToken)
        }

    suspend fun getConversations(accessToken: String): JSONObject =
        withContext(Dispatchers.IO) {
            request("/api/chat/conversations", "GET", token = accessToken)
        }

    suspend fun getConversation(accessToken: String, conversationId: String): JSONObject =
        withContext(Dispatchers.IO) {
            require(conversationId.isNotBlank())
            request("/api/chat/conversations/${segment(conversationId)}", "GET", token = accessToken)
        }

    suspend fun startConversation(accessToken: String, targetUserId: String): JSONObject =
        withContext(Dispatchers.IO) {
            require(targetUserId.isNotBlank())
            request(
                "/api/chat/conversations",
                "POST",
                JSONObject().put("targetUserId", targetUserId),
                accessToken
            )
        }

    suspend fun sendMessage(
        accessToken: String,
        conversationId: String,
        message: String? = null,
        voiceNote: JSONObject? = null
    ): JSONObject = withContext(Dispatchers.IO) {
        require(conversationId.isNotBlank())
        require(!message.isNullOrBlank() || voiceNote != null) {
            "A message or voice note is required."
        }
        val body = JSONObject()
        if (!message.isNullOrBlank()) body.put("message", message)
        if (voiceNote != null) body.put("voiceNote", voiceNote)
        request(
            "/api/chat/conversations/${segment(conversationId)}/messages",
            "POST",
            body,
            accessToken
        )
    }

    /**
     * Uploads a recorded voice file to GiftRush's private chat-media bucket.
     * The returned URL is a time-limited signed URL created by the server.
     */
    suspend fun uploadVoiceNote(accessToken: String, file: File): UploadedVoiceNote =
        withContext(Dispatchers.IO) {
            require(accessToken.isNotBlank()) { "Connect your GiftRush account first." }
            require(file.isFile && file.length() > 0L && file.length() <= MAX_UPLOAD_BYTES) {
                "Voice note must be a valid file no larger than 15 MB."
            }
            val mime = GiftRushVoiceUploadPolicy.mimeTypeFor(file.extension)
                ?: throw IllegalArgumentException("This voice-note format is not supported by GiftRush chat storage.")
            val encoded = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
            val response = request(
                path = "/api/media/upload",
                method = "POST",
                body = JSONObject()
                    .put("fileBase64", encoded)
                    .put("mimeType", mime)
                    .put("fileName", file.name.take(120))
                    .put("bucket", "giftrush-chat-media"),
                token = accessToken
            )
            val url = response.optString("mediaUrl").ifBlank { response.optString("publicUrl") }
            val storagePath = response.optString("storagePath")
            require(url.startsWith("https://") && storagePath.isNotBlank()) {
                "GiftRush did not return a secure voice-note storage reference."
            }
            UploadedVoiceNote(url, storagePath, mime, file.length())
        }

    suspend fun sendVoiceNote(
        accessToken: String,
        conversationId: String,
        file: File,
        durationSeconds: Int,
        waveform: List<Int> = emptyList()
    ): JSONObject {
        require(durationSeconds in 1..600) { "Voice note duration must be between 1 second and 10 minutes." }
        val uploaded = uploadVoiceNote(accessToken, file)
        val waveformJson = JSONArray()
        waveform.take(48).forEach { waveformJson.put(it.coerceIn(0, 100)) }
        val voicePayload = JSONObject()
            .put("url", uploaded.url)
            .put("storagePath", uploaded.storagePath)
            .put("duration", durationSeconds)
            .put("waveformData", waveformJson)
        return sendMessage(
            accessToken = accessToken,
            conversationId = conversationId,
            voiceNote = voicePayload
        )
    }

    suspend fun startVoiceCall(accessToken: String, calleeUserId: String): JSONObject =
        withContext(Dispatchers.IO) {
            request(
                "/api/calls",
                "POST",
                JSONObject().put("calleeId", calleeUserId).put("callType", "voice"),
                accessToken
            )
        }

    suspend fun startVideoCall(accessToken: String, calleeUserId: String): JSONObject =
        withContext(Dispatchers.IO) {
            request(
                "/api/calls",
                "POST",
                JSONObject().put("calleeId", calleeUserId).put("callType", "video"),
                accessToken
            )
        }

    suspend fun getIncomingCalls(accessToken: String): JSONObject =
        withContext(Dispatchers.IO) {
            request("/api/calls/incoming", "GET", token = accessToken)
        }

    suspend fun acceptCall(accessToken: String, callId: String): JSONObject =
        withContext(Dispatchers.IO) {
            request("/api/calls/${segment(callId)}/accept", "POST", JSONObject(), accessToken)
        }

    suspend fun declineCall(accessToken: String, callId: String): JSONObject =
        withContext(Dispatchers.IO) {
            request("/api/calls/${segment(callId)}/decline", "POST", JSONObject(), accessToken)
        }

    suspend fun endCall(accessToken: String, callId: String): JSONObject =
        withContext(Dispatchers.IO) {
            request("/api/calls/${segment(callId)}/end", "POST", JSONObject(), accessToken)
        }

    suspend fun sendCallSignal(
        accessToken: String,
        callId: String,
        signalType: String,
        payload: JSONObject
    ): JSONObject = withContext(Dispatchers.IO) {
        require(signalType in setOf("offer", "answer", "ice"))
        request(
            "/api/calls/${segment(callId)}/signals",
            "POST",
            JSONObject().put("signalType", signalType).put("payload", payload),
            accessToken
        )
    }

    suspend fun getCallSignals(
        accessToken: String,
        callId: String,
        after: String? = null
    ): JSONObject = withContext(Dispatchers.IO) {
        val query = after?.takeIf { it.isNotBlank() }
            ?.let { "?after=" + java.net.URLEncoder.encode(it, "UTF-8") }.orEmpty()
        request("/api/calls/${segment(callId)}/signals$query", "GET", token = accessToken)
    }

    private fun request(
        path: String,
        method: String,
        body: JSONObject? = null,
        token: String? = null
    ): JSONObject {
        require(path.startsWith("/api/") && !path.contains("..")) { "Invalid online service path." }
        val connection = (URL(BASE_URL + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            if (!token.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(body.toString()) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val parsed = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
            if (status !in 200..299) {
                val message = parsed.optString("error").ifBlank {
                    parsed.optString("message").ifBlank { "Online service returned HTTP $status." }
                }
                throw GiftRushOnlineException(message, status)
            }
            return parsed
        } finally {
            connection.disconnect()
        }
    }

    private fun segment(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}

internal class GiftRushOnlineException(
    message: String,
    val statusCode: Int? = null
) : Exception(message)
