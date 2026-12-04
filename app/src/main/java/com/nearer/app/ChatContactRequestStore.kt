package com.nearer.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Small local store for first-message requests.
 *
 * The message bodies stay in NearbyIncomingMessageInbox (the existing encrypted
 * durable inbox) until the user accepts or declines. This store keeps only the
 * request card metadata and accepted peer IDs.
 */
internal object ChatContactRequestStore {
    private const val PREFS = "nearer_chat_inbox"
    private const val REQUESTS_KEY = "contact_requests"
    private const val ACCEPTED_KEY = "accepted_contact_request_ids"
    private const val MAX_REQUESTS = 100

    fun pending(context: Context): List<ChatPrivacyPolicy.ContactRequest> =
        loadAll(context).filter { it.state == ChatPrivacyPolicy.RequestState.PENDING }
            .sortedByDescending { it.createdAtMillis }

    fun acceptedPeerIds(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(ACCEPTED_KEY, emptySet()).orEmpty()
            .mapNotNull(BlockedPeerPolicy::normalize)
            .toSet()

    fun shouldCreateRequest(context: Context, peerId: String?): Boolean {
        val normalized = BlockedPeerPolicy.normalize(peerId) ?: return false
        val peopleIds = context.getSharedPreferences("nearer_people", Context.MODE_PRIVATE)
            .getStringSet("saved_nearer_ids", emptySet()).orEmpty()
        val trustedIds = peopleIds + acceptedPeerIds(context)
        val blockedIds = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet("blocked_peer_ids", emptySet()).orEmpty()
        return ChatPrivacyPolicy.shouldCreateContactRequest(
            peerId = normalized,
            identityVerified = TrustedPeerKeyStore.hasPinnedPeer(context, normalized),
            trustedPeerIds = trustedIds,
            blockedPeerIds = blockedIds
        )
    }

    fun upsert(context: Context, peerId: String?, displayName: String): ChatPrivacyPolicy.ContactRequest? {
        val normalized = BlockedPeerPolicy.normalize(peerId) ?: return null
        val all = loadAll(context).toMutableList()
        val existing = all.firstOrNull {
            BlockedPeerPolicy.normalize(it.peerId) == normalized &&
                it.state == ChatPrivacyPolicy.RequestState.PENDING
        }
        if (existing != null) return existing

        val safeName = displayName.filterNot { Character.isISOControl(it) }
            .replace(Regex("\\s+"), " ").trim().take(48).ifBlank { "NeaRer user" }
        val request = ChatPrivacyPolicy.ContactRequest(
            peerId = normalized,
            displayName = safeName,
            createdAtMillis = System.currentTimeMillis()
        )
        all.removeAll { BlockedPeerPolicy.normalize(it.peerId) == normalized }
        all.add(request)
        if (!saveAll(context, all.takeLast(MAX_REQUESTS))) return null
        return request
    }

    fun accept(context: Context, peerId: String?): Boolean {
        val normalized = BlockedPeerPolicy.normalize(peerId) ?: return false
        val all = loadAll(context).toMutableList()
        val index = all.indexOfFirst {
            BlockedPeerPolicy.normalize(it.peerId) == normalized &&
                it.state == ChatPrivacyPolicy.RequestState.PENDING
        }
        if (index < 0) return false
        val accepted = ChatPrivacyPolicy.transitionRequest(
            all[index], ChatPrivacyPolicy.RequestState.ACCEPTED
        ) ?: return false
        all[index] = accepted
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val acceptedIds = acceptedPeerIds(context) + normalized
        if (!prefs.edit()
                .putStringSet(ACCEPTED_KEY, acceptedIds)
                .putString(REQUESTS_KEY, encode(all))
                .commit()) return false

        // Accepted requests become normal People entries too. The accepted set above
        // remains the source of truth if this secondary display-list write ever fails.
        val people = context.getSharedPreferences("nearer_people", Context.MODE_PRIVATE)
        val savedIds = people.getStringSet("saved_nearer_ids", emptySet()).orEmpty() + normalized
        people.edit().putStringSet("saved_nearer_ids", savedIds).apply()
        return true
    }

    fun decline(context: Context, peerId: String?): Boolean =
        transition(context, peerId, ChatPrivacyPolicy.RequestState.DECLINED)

    fun block(context: Context, peerId: String?): Boolean {
        val normalized = BlockedPeerPolicy.normalize(peerId) ?: return false
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val blocked = BlockedPeerPolicy.add(
            normalized, prefs.getStringSet("blocked_peer_ids", emptySet()).orEmpty()
        )
        val all = loadAll(context).toMutableList()
        val index = all.indexOfFirst {
            BlockedPeerPolicy.normalize(it.peerId) == normalized &&
                it.state == ChatPrivacyPolicy.RequestState.PENDING
        }
        if (index >= 0) {
            val blockedRequest = ChatPrivacyPolicy.transitionRequest(
                all[index], ChatPrivacyPolicy.RequestState.BLOCKED
            ) ?: return false
            all[index] = blockedRequest
        }
        return prefs.edit()
            .putStringSet("blocked_peer_ids", blocked)
            .putString(REQUESTS_KEY, encode(all))
            .commit()
    }

    private fun transition(
        context: Context,
        peerId: String?,
        next: ChatPrivacyPolicy.RequestState
    ): Boolean {
        val normalized = BlockedPeerPolicy.normalize(peerId) ?: return false
        val all = loadAll(context).toMutableList()
        val index = all.indexOfFirst {
            BlockedPeerPolicy.normalize(it.peerId) == normalized &&
                it.state == ChatPrivacyPolicy.RequestState.PENDING
        }
        if (index < 0) return false
        val updated = ChatPrivacyPolicy.transitionRequest(all[index], next) ?: return false
        all[index] = updated
        return saveAll(context, all)
    }

    private fun loadAll(context: Context): List<ChatPrivacyPolicy.ContactRequest> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(REQUESTS_KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val peerId = BlockedPeerPolicy.normalize(item.optString("peerId")) ?: return@mapNotNull null
                val state = runCatching {
                    ChatPrivacyPolicy.RequestState.valueOf(item.optString("state"))
                }.getOrNull() ?: return@mapNotNull null
                val createdAt = item.optLong("createdAtMillis", -1L)
                if (createdAt < 0L) return@mapNotNull null
                val name = item.optString("displayName").filterNot { Character.isISOControl(it) }
                    .replace(Regex("\\s+"), " ").trim().take(48).ifBlank { "NeaRer user" }
                ChatPrivacyPolicy.ContactRequest(peerId, name, createdAt, state)
            }.takeLast(MAX_REQUESTS)
        }.getOrDefault(emptyList())
    }

    private fun saveAll(context: Context, requests: List<ChatPrivacyPolicy.ContactRequest>): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(REQUESTS_KEY, encode(requests.takeLast(MAX_REQUESTS)))
            .commit()

    private fun encode(requests: List<ChatPrivacyPolicy.ContactRequest>): String {
        val array = JSONArray()
        requests.takeLast(MAX_REQUESTS).forEach { request ->
            val peerId = BlockedPeerPolicy.normalize(request.peerId) ?: return@forEach
            val name = request.displayName.filterNot { Character.isISOControl(it) }
                .replace(Regex("\\s+"), " ").trim().take(48).ifBlank { "NeaRer user" }
            if (request.createdAtMillis < 0L) return@forEach
            array.put(JSONObject()
                .put("peerId", peerId)
                .put("displayName", name)
                .put("createdAtMillis", request.createdAtMillis)
                .put("state", request.state.name))
        }
        return array.toString()
    }
}
