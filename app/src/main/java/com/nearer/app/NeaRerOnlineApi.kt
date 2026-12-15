package com.nearer.app

import android.util.Base64
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Online bridge to the existing NeaRer application API.
 *
 * The Android app never receives a Supabase service-role key. All privileged
 * storage/database operations stay behind NeaRer's authenticated server.
 */
internal object NeaRerOnlineApi {
    @Volatile private var sessionStore: NeaRerOnlineSessionStore? = null
    private val refreshLock = Any()

    fun configureSessionStore(context: Context) {
        sessionStore = NeaRerOnlineSessionStore(context.applicationContext)
    }

    private val BASE_URL: String get() = BuildConfig.NEARER_API_BASE_URL.trim().trimEnd('/')
    internal val isConfigured: Boolean get() = runCatching {
        val uri = URI(BASE_URL)
        uri.scheme.equals("https", true) &&
            !uri.host.isNullOrBlank() &&
            uri.userInfo == null &&
            uri.port == -1 &&
            (uri.path.isNullOrEmpty() || uri.path == "/") &&
            uri.rawQuery == null &&
            uri.rawFragment == null
    }.getOrDefault(false)
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val MAX_UPLOAD_BYTES = NeaRerVoiceUploadPolicy.MAX_UPLOAD_BYTES
    private const val TUS_CHUNK_BYTES = 6 * 1024 * 1024
    private val tusClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(java.time.Duration.ofMillis(CONNECT_TIMEOUT_MS.toLong()))
            // Slow or unstable mobile data must not time out a multi-megabyte audio chunk too quickly.
            .readTimeout(java.time.Duration.ofMinutes(10))
            .writeTimeout(java.time.Duration.ofMinutes(10))
            .retryOnConnectionFailure(false)
            .build()
    }

    data class OnlineAccount(
        val accessToken: String,
        val refreshToken: String,
        val userId: String,
        val displayName: String,
        val username: String
    )

    data class UploadedVoiceNote(
        val storagePath: String,
        val mimeType: String,
        val byteCount: Long
    )

    private data class VoiceUploadTicket(
        val uploadUrl: String,
        val token: String,
        val publishableKey: String,
        val storagePath: String,
        val bucketName: String
    )

    suspend fun login(emailOrUsername: String, password: String): OnlineAccount =
        withContext(Dispatchers.IO) {
            val cleanIdentity = emailOrUsername.trim()
            require(cleanIdentity.isNotBlank()) { "Enter your NeaRer email or username." }
            require(password.isNotBlank()) { "Enter your NeaRer password." }
            val response = request(
                path = "/api/auth/login",
                method = "POST",
                body = JSONObject()
                    .put("emailOrUsername", cleanIdentity)
                    .put("password", password)
            )
            val credentials = NeaRerOnlineLoginPolicy.parse(response)
                ?: throw IllegalStateException(
                    "NeaRer could not complete your secure account sign-in. Please try again."
                )
            OnlineAccount(
                accessToken = credentials.accessToken,
                refreshToken = credentials.refreshToken,
                userId = credentials.userId,
                displayName = credentials.displayName,
                username = credentials.username
            )
        }

    suspend fun registerAccount(body: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            request("/api/auth/register", "POST", body)
        }

    suspend fun getMyAccount(accessToken: String): JSONObject =
        withContext(Dispatchers.IO) {
            request("/api/auth/me", "GET", token = accessToken)
        }

    suspend fun logout(accessToken: String): JSONObject =
        withContext(Dispatchers.IO) {
            require(accessToken.isNotBlank()) { "No active NeaRer account session." }
            request("/api/auth/logout", "POST", JSONObject(), accessToken)
        }

    suspend fun requestPasswordReset(email: String): String =
        withContext(Dispatchers.IO) {
            val cleanEmail = email.trim()
            require(cleanEmail.contains("@") && cleanEmail.length <= 254) {
                "Enter the email address linked to your NeaRer account."
            }
            val response = request(
                "/api/auth/forgot-password",
                "POST",
                JSONObject().put("email", cleanEmail)
            )
            response.optString("message").ifBlank {
                "If an account exists for that email, a password reset link has been sent."
            }
        }

    suspend fun getStories(accessToken: String): JSONObject =
        withContext(Dispatchers.IO) { request("/api/stories", "GET", token = accessToken) }

    suspend fun createTextStory(accessToken: String, content: String): JSONObject =
        withContext(Dispatchers.IO) {
            val clean = content.trim()
            require(clean.isNotBlank() && clean.length <= 1000) { "A story must contain 1–1,000 characters." }
            request("/api/stories", "POST", JSONObject().put("content", clean), accessToken)
        }

    suspend fun viewStory(accessToken: String, storyId: String): JSONObject =
        withContext(Dispatchers.IO) {
            require(storyId.isNotBlank())
            request("/api/stories/${segment(storyId)}/view", "POST", JSONObject(), accessToken)
        }

    suspend fun deleteStory(accessToken: String, storyId: String): JSONObject =
        withContext(Dispatchers.IO) {
            require(storyId.isNotBlank())
            request("/api/stories/${segment(storyId)}", "DELETE", token = accessToken)
        }

    /** Social feed reads are explicit online requests; nothing is cached as local chat data. */
    suspend fun getSocialFeed(accessToken: String, page: Int = 1, limit: Int = 20): JSONObject =
        withContext(Dispatchers.IO) {
            require(page > 0 && limit in 1..30)
            request("/api/social/feed?page=$page&limit=$limit", "GET", token = accessToken)
        }

    suspend fun createSocialPost(
        accessToken: String,
        content: String,
        postType: String = "POST"
    ): JSONObject = withContext(Dispatchers.IO) {
        val clean = content.trim()
        require(clean.isNotBlank() && clean.length <= 5000) { "Write something before publishing (up to 5,000 characters)." }
        val type = postType.trim().uppercase()
        require(type in setOf("POST", "HELP", "MARKET", "SKILL", "MOMENT")) { "Choose a supported post type." }
        request("/api/social/posts", "POST", JSONObject().put("content", clean).put("postType", type), accessToken)
    }

    suspend fun reactToSocialPost(accessToken: String, postId: String, reaction: String): JSONObject =
        withContext(Dispatchers.IO) {
            require(postId.isNotBlank())
            when (reaction) {
                "like" -> request("/api/social/posts/${segment(postId)}/like", "POST", JSONObject(), accessToken)
                "love" -> request("/api/social/posts/${segment(postId)}/love", "POST", JSONObject(), accessToken)
                "save" -> request("/api/social/posts/${segment(postId)}/save", "POST", JSONObject(), accessToken)
                else -> throw IllegalArgumentException("Unsupported post reaction.")
            }
        }

    suspend fun getSocialPostComments(accessToken: String, postId: String): JSONObject =
        withContext(Dispatchers.IO) {
            require(postId.isNotBlank())
            request("/api/social/posts/${segment(postId)}/comments", "GET", token = accessToken)
        }

    suspend fun addSocialPostComment(accessToken: String, postId: String, message: String): JSONObject =
        withContext(Dispatchers.IO) {
            val clean = message.trim()
            require(postId.isNotBlank() && clean.isNotBlank() && clean.length <= 2000) {
                "A comment is required and must be 2,000 characters or fewer."
            }
            request("/api/social/posts/${segment(postId)}/comments", "POST", JSONObject().put("message", clean), accessToken)
        }

    suspend fun getNotifications(accessToken: String, page: Int = 1, limit: Int = 20): JSONObject =
        withContext(Dispatchers.IO) {
            require(page > 0 && limit in 1..50)
            request("/api/notifications?page=$page&limit=$limit", "GET", token = accessToken)
        }

    suspend fun markNotificationRead(accessToken: String, notificationId: String): JSONObject =
        withContext(Dispatchers.IO) {
            require(notificationId.isNotBlank())
            request("/api/notifications/${segment(notificationId)}/read", "POST", JSONObject(), accessToken)
        }

    suspend fun markAllNotificationsRead(accessToken: String): JSONObject =
        withContext(Dispatchers.IO) {
            request("/api/notifications/read-all", "POST", JSONObject(), accessToken)
        }

    suspend fun deleteNotification(accessToken: String, notificationId: String): JSONObject =
        withContext(Dispatchers.IO) {
            require(notificationId.isNotBlank())
            request("/api/notifications/${segment(notificationId)}", "DELETE", token = accessToken)
        }

    suspend fun getNotificationPreferences(accessToken: String): JSONObject =
        withContext(Dispatchers.IO) {
            request("/api/notifications/preferences", "GET", token = accessToken)
        }

    suspend fun updateNotificationPreferences(accessToken: String, preferences: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            request("/api/notifications/preferences", "PUT", JSONObject().put("preferences", preferences), accessToken)
        }

    suspend fun getOnlineContacts(accessToken: String, query: String = ""): JSONObject =
        withContext(Dispatchers.IO) {
            val suffix = query.trim().takeIf { it.isNotEmpty() }
                ?.let { "?q=" + java.net.URLEncoder.encode(it, "UTF-8") } ?: ""
            request("/api/chat/contacts$suffix", "GET", token = accessToken)
        }

    /** Public profile endpoint used by the existing NeaRer account service. */
    suspend fun getPublicChatProfile(accessToken: String, userId: String): JSONObject =
        withContext(Dispatchers.IO) {
            require(accessToken.isNotBlank()) { "Connect your NeaRer account first." }
            require(userId.isNotBlank()) { "This member does not have a valid online identity." }
            request("/api/users/public/${segment(userId)}", "GET", token = accessToken)
        }

    /**
     * Uploads the locally compressed owner photo through the existing authenticated
     * NeaRer account endpoint. The app never writes directly to Supabase Storage.
     */
    suspend fun uploadMyProfilePhoto(accessToken: String, photoPath: String): String = withContext(Dispatchers.IO) {
        require(accessToken.isNotBlank()) {
            "Sign in to your NeaRer account to sync your profile photo."
        }
        val file = File(photoPath)
        require(file.isFile && file.length() in 1..(5L * 1024L * 1024L)) {
            "Choose a profile photo smaller than 5 MB."
        }
        val bytes = file.readBytes()
        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        val response = request(
            "/api/users/profile-photo/upload",
            "POST",
            JSONObject()
                .put("photoBase64", "data:image/jpeg;base64,$encoded")
                .put("mimeType", "image/jpeg")
                .put("fileName", "nearer-profile.jpg"),
            accessToken
        )
        response.optString("profilePhotoUrl")
            .takeIf { it.startsWith("https://") }
            ?: throw IllegalStateException("The server did not return a secure profile photo URL.")
    }

    suspend fun getMyCapabilities(accessToken: String): JSONObject =
        withContext(Dispatchers.IO) {
            request("/api/capabilities/me", "GET", token = accessToken)
        }

    suspend fun createCapability(
        accessToken: String,
        capabilityType: String,
        title: String,
        description: String,
        availability: String
    ): JSONObject = withContext(Dispatchers.IO) {
        val type = capabilityType.trim().uppercase()
        require(type in setOf("MARKETPLACE", "SKILL", "SERVICE", "OTHER")) { "Choose a supported online listing type." }
        require(title.isNotBlank() && title.length <= 160) { "Listing name must be between 1 and 160 characters." }
        require(description.length <= 2000) { "Listing description must be 2,000 characters or fewer." }
        require(availability in setOf("AVAILABLE", "LIMITED", "UNAVAILABLE")) { "Choose a valid availability status." }
        request(
            "/api/capabilities",
            "POST",
            JSONObject()
                .put("capabilityType", type)
                .put("title", title.trim())
                .put("description", description.trim())
                .put("availability", availability),
            accessToken
        )
    }

    suspend fun createMarketplaceListing(
        accessToken: String,
        listingType: String,
        category: String,
        title: String,
        description: String,
        price: Double?,
        currency: String,
        locationText: String,
        isNegotiable: Boolean,
        condition: String = "NEW"
    ): JSONObject = withContext(Dispatchers.IO) {
        val type = listingType.trim().uppercase()
        require(type in setOf("PRODUCT", "SERVICE")) { "Choose Product or Service." }
        require(title.isNotBlank() && title.length <= 300) { "Listing title is required." }
        require(description.isNotBlank() && description.length <= 5000) { "Add a description before publishing." }
        require(price == null || (price.isFinite() && price >= 0.0)) { "Enter a valid listing price." }
        request(
            "/api/marketplace/listings",
            "POST",
            JSONObject()
                .put("listingType", type)
                .put("category", category.trim())
                .put("title", title.trim())
                .put("description", description.trim())
                .put("price", price ?: JSONObject.NULL)
                .put("currency", currency.trim().ifBlank { "NGN" })
                .put("locationText", locationText.trim())
                .put("isNegotiable", isNegotiable)
                .put("condition", if (type == "PRODUCT") condition else "NOT_APPLICABLE"),
            accessToken
        )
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

    suspend fun createGroup(
        accessToken: String,
        title: String,
        memberIds: List<String>,
        description: String = "",
        roomType: String = "group"
    ): JSONObject = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotBlank() && cleanTitle.length <= 100) {
            "Group name must be between 1 and 100 characters."
        }
        require(description.length <= 2000) { "Group description must be 2,000 characters or fewer." }
        require(roomType in setOf("group", "channel", "community")) { "Choose a valid room type." }
        val members = JSONArray()
        memberIds.filter { it.isNotBlank() }.distinct().forEach { members.put(it) }
        request(
            "/api/chat/groups",
            "POST",
            JSONObject()
                .put("title", cleanTitle)
                .put("description", description.trim())
                .put("roomType", roomType)
                .put("memberIds", members),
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
     * Uploads directly to Supabase Storage using a short-lived ticket issued by
     * NeaRer. Audio bytes never pass through the Vercel API request body.
     */
    suspend fun uploadVoiceNote(accessToken: String, file: File): UploadedVoiceNote =
        withContext(Dispatchers.IO) {
            require(accessToken.isNotBlank()) { "Connect your NeaRer account first." }
            require(BuildConfig.NEARER_VOICE_BUCKET_NAME.isNotBlank()) { "NeaRer voice storage is not configured yet." }
            require(file.isFile && file.length() > 0L && file.length() <= MAX_UPLOAD_BYTES) {
                "Voice note must be a valid file no larger than 15 MB."
            }
            val mime = NeaRerVoiceUploadPolicy.mimeTypeFor(file.extension)
                ?: throw IllegalArgumentException("This voice-note format is not supported in NeaRer Chats.")
            val ticketResponse = request(
                path = "/api/media/upload-ticket",
                method = "POST",
                body = JSONObject()
                    .put("mimeType", mime)
                    .put("byteCount", file.length()),
                token = accessToken
            )
            val ticket = VoiceUploadTicket(
                uploadUrl = ticketResponse.optString("uploadUrl"),
                token = ticketResponse.optString("token"),
                publishableKey = ticketResponse.optString("publishableKey"),
                storagePath = ticketResponse.optString("storagePath"),
                bucketName = ticketResponse.optString("bucketName").ifBlank { BuildConfig.NEARER_VOICE_BUCKET_NAME }
            )
            require(
                ticket.uploadUrl.startsWith("https://") &&
                    ticket.uploadUrl.contains(".storage.supabase.co/") &&
                    ticket.token.isNotBlank() &&
                    ticket.publishableKey.isNotBlank() &&
                    ticket.storagePath.isNotBlank() &&
                    ticket.bucketName.isNotBlank()
            ) { "NeaRer could not prepare secure voice-note storage." }
            uploadTusFile(file, mime, ticket)
            UploadedVoiceNote(ticket.storagePath, mime, file.length())
        }

    private fun uploadTusFile(
        file: File,
        mimeType: String,
        ticket: VoiceUploadTicket
    ) {
        val metadata = listOf(
            "bucketName" to ticket.bucketName,
            "objectName" to ticket.storagePath,
            "contentType" to mimeType,
            "cacheControl" to "3600"
        ).joinToString(",") { (key, value) ->
            "$key " + Base64.encodeToString(value.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        }

        val createRequest = Request.Builder()
            .url(ticket.uploadUrl)
            .post(ByteArray(0).toRequestBody(null))
            .header("Tus-Resumable", "1.0.0")
            .header("Upload-Length", file.length().toString())
            .header("Upload-Metadata", metadata)
            .header("x-signature", ticket.token)
            .header("apikey", ticket.publishableKey)
            .build()
        val uploadLocation = tusClient.newCall(createRequest).execute().use { response ->
            if (response.code != 201) {
                throw NeaRerOnlineException("Supabase could not start the voice upload (HTTP ${response.code}).", response.code)
            }
            response.header("Location")
                ?: throw IllegalStateException("Supabase did not return an upload location.")
        }
        val target = URL(URL(ticket.uploadUrl), uploadLocation)
        var offset = 0L
        file.inputStream().buffered().use { input ->
            while (offset < file.length()) {
                val chunkLength = minOf(TUS_CHUNK_BYTES.toLong(), file.length() - offset).toInt()
                val chunk = ByteArray(chunkLength)
                var filled = 0
                while (filled < chunkLength) {
                    val read = input.read(chunk, filled, chunkLength - filled)
                    if (read < 0) throw IllegalStateException("The voice recording ended unexpectedly during upload.")
                    filled += read
                }
                val patchRequest = Request.Builder()
                    .url(target)
                    .patch(chunk.toRequestBody("application/offset+octet-stream".toMediaType()))
                    .header("Tus-Resumable", "1.0.0")
                    .header("Upload-Offset", offset.toString())
                    .header("x-signature", ticket.token)
                    .header("apikey", ticket.publishableKey)
                    .build()
                tusClient.newCall(patchRequest).execute().use { response ->
                    if (response.code != 204) {
                        throw NeaRerOnlineException("Voice upload stopped at $offset bytes (HTTP ${response.code}).", response.code)
                    }
                    offset = response.header("Upload-Offset")?.toLongOrNull()
                        ?: (offset + chunkLength)
                }
            }
        }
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

    data class RoomsRealtimeCredentials(val websocketUrl: String, val accessToken: String)

    suspend fun roomsRealtimeCredentials(): RoomsRealtimeCredentials = withContext(Dispatchers.IO) {
        // Reuse the authenticated Rooms request path so an expired access token is
        // refreshed through the existing encrypted session store before WebSocket join.
        roomsGet("my_entitlements")
        val token = sessionStore?.readSession()?.accessToken
            ?: throw IllegalStateException("Sign in to your NeaRer online account to join live room updates.")
        val base = URI(BuildConfig.NEARER_SUPABASE_URL.trim())
        val publishableKey = BuildConfig.NEARER_SUPABASE_PUBLISHABLE_KEY.trim()
        require(base.scheme.equals("https", true) && !base.host.isNullOrBlank() && publishableKey.startsWith("sb_publishable_")) {
            "NeaRer Realtime is not configured."
        }
        val encodedKey = java.net.URLEncoder.encode(publishableKey, "UTF-8")
        RoomsRealtimeCredentials(
            websocketUrl = "wss://" + base.host + "/realtime/v1/websocket?apikey=" + encodedKey + "&vsn=1.0.0",
            accessToken = token
        )
    }

    suspend fun roomsGet(action: String, params: Map<String, String> = emptyMap()): JSONObject =
        withContext(Dispatchers.IO) {
            val query = buildList {
                add("action=" + java.net.URLEncoder.encode(action, "UTF-8"))
                params.forEach { (key, value) ->
                    add(java.net.URLEncoder.encode(key, "UTF-8") + "=" + java.net.URLEncoder.encode(value, "UTF-8"))
                }
            }.joinToString("&")
            roomsRequest("GET", query, null)
        }

    suspend fun roomsPost(body: JSONObject): JSONObject =
        withContext(Dispatchers.IO) { roomsRequest("POST", "", body) }

    private fun roomsRequest(method: String, query: String, body: JSONObject?): JSONObject {
        val store = sessionStore
        val observed = store?.readSession()
        val token = observed?.accessToken?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Sign in to your NeaRer online account to use Rooms.")
        return try {
            executeRoomsRequest(method, query, body, token)
        } catch (error: NeaRerOnlineException) {
            if (error.statusCode != 401 || observed.refreshToken.isBlank()) throw error
            val refreshed = refreshStoredSession(store, observed)
                ?: throw IllegalStateException("Your online session expired. Please sign in again.")
            executeRoomsRequest(method, query, body, refreshed)
        }
    }

    private fun executeRoomsRequest(method: String, query: String, body: JSONObject?, token: String): JSONObject {
        val base = BuildConfig.NEARER_ROOMS_FUNCTION_URL.trim().trimEnd('/')
        val publishableKey = BuildConfig.NEARER_SUPABASE_PUBLISHABLE_KEY.trim()
        require(base.startsWith("https://") && publishableKey.startsWith("sb_publishable_")) {
            "NeaRer Rooms online services are not configured."
        }
        val endpoint = base + if (query.isBlank()) "" else "?" + query
        val connection = (java.net.URL(endpoint).openConnection() as java.net.HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("apikey", publishableKey)
            setRequestProperty("Authorization", "Bearer " + token)
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(body.toString()) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val parsed = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
            if (status !in 200..299) {
                val message = parsed.optString("error").ifBlank { parsed.optString("message").ifBlank { "Rooms service returned HTTP " + status + "." } }
                throw NeaRerOnlineException(message, status)
            }
            return parsed
        } finally { connection.disconnect() }
    }
    suspend fun uploadVerificationDocument(
        bucket: String,
        path: String,
        token: String,
        mimeType: String,
        bytes: ByteArray
    ) = withContext(Dispatchers.IO) {
        require(bucket == "nearer-room-verification") { "Invalid verification storage bucket." }
        require(path.isNotBlank() && token.isNotBlank()) { "The secure upload link is incomplete." }
        require(mimeType in setOf("application/pdf", "image/jpeg", "image/png")) { "Only PDF, JPG and PNG documents are accepted." }
        require(bytes.isNotEmpty() && bytes.size <= 10 * 1024 * 1024) { "The document must be between 1 byte and 10 MB." }
        val base = BuildConfig.NEARER_SUPABASE_URL.trim().trimEnd('/')
        val publishableKey = BuildConfig.NEARER_SUPABASE_PUBLISHABLE_KEY.trim()
        require(base.startsWith("https://") && publishableKey.startsWith("sb_publishable_")) {
            "NeaRer secure document upload is not configured."
        }
        val encodedPath = path.split('/').joinToString("/") {
            java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20")
        }
        val encodedToken = java.net.URLEncoder.encode(token, "UTF-8")
        val endpoint = "$base/storage/v1/object/upload/sign/$bucket/$encodedPath?token=$encodedToken"
        val connection = (java.net.URL(endpoint).openConnection() as java.net.HttpURLConnection).apply {
            requestMethod = "PUT"
            doOutput = true
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Content-Type", mimeType)
            setRequestProperty("apikey", publishableKey)
            setRequestProperty("x-upsert", "false")
            setFixedLengthStreamingMode(bytes.size)
        }
        try {
            connection.outputStream.use { it.write(bytes) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val parsed = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
                val message = parsed.optString("message").ifBlank {
                    parsed.optString("error").ifBlank { "Secure document upload failed (HTTP $status)." }
                }
                throw NeaRerOnlineException(message, status)
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun request(
        path: String,
        method: String,
        body: JSONObject? = null,
        token: String? = null
    ): JSONObject {
        require(path.startsWith("/api/") && !path.contains("..")) { "Invalid online service path." }
        val store = sessionStore
        val storedSession = store?.readSession()
        // Once configured, the encrypted store is authoritative. A cleared account
        // must not keep working through a stale token held by an older screen.
        val activeToken = if (token.isNullOrBlank()) null else if (store != null) storedSession?.accessToken else token
        return try {
            executeRequest(path, method, body, activeToken)
        } catch (error: NeaRerOnlineException) {
            if (!NeaRerOnlineSessionPolicy.shouldAttemptRefresh(
                    statusCode = error.statusCode,
                    hasBearerToken = !activeToken.isNullOrBlank(),
                    hasRefreshToken = !storedSession?.refreshToken.isNullOrBlank(),
                    alreadyRetried = false
                )
            ) throw error

            val refreshedToken = try {
                refreshStoredSession(store, storedSession)
            } catch (refreshError: Exception) {
                val refreshStatus = (refreshError as? NeaRerOnlineException)?.statusCode
                if (NeaRerOnlineSessionPolicy.shouldClearSession(refreshStatus)) store?.clear()
                throw refreshError
            } ?: throw error

            executeRequest(path, method, body, refreshedToken)
        }
    }

    private fun refreshStoredSession(
        store: NeaRerOnlineSessionStore?,
        observedSession: NeaRerOnlineSession?
    ): String? {
        if (store == null || observedSession?.refreshToken.isNullOrBlank()) return null
        synchronized(refreshLock) {
            val latest = store.readSession() ?: return null
            // Another request may already have rotated the refresh token.
            if (latest.accessToken != observedSession.accessToken) return latest.accessToken
            val response = executeRequest(
                path = "/api/auth/refresh",
                method = "POST",
                body = JSONObject().put("refreshToken", latest.refreshToken),
                token = null
            )
            val accessToken = response.optString("token").trim()
            val refreshToken = response.optString("refreshToken").trim()
            require(accessToken.isNotBlank() && refreshToken.isNotBlank()) {
                "NeaRer could not refresh your secure account session."
            }
            store.saveSession(accessToken, refreshToken)
            return accessToken
        }
    }

    private fun executeRequest(
        path: String,
        method: String,
        body: JSONObject? = null,
        token: String? = null
    ): JSONObject {
        require(isConfigured) { "NeaRer online services are not configured yet." }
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
                throw NeaRerOnlineException(message, status)
            }
            return parsed
        } finally {
            connection.disconnect()
        }
    }

    private fun segment(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}

internal class NeaRerOnlineException(
    message: String,
    val statusCode: Int? = null
) : Exception(message)
