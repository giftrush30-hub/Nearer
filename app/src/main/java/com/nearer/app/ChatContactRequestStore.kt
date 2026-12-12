package com.nearer.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local metadata for first-message requests. Message bodies remain in the
 * encrypted NearbyIncomingMessageInbox until the user accepts or discards them.
 */
internal object ChatContactRequestStore {
    private const val PREFS = "nearer_chat_inbox"
    private const val REQUESTS_KEY = "contact_requests"
    private const val ACCEPTED_KEY = "accepted_contact_request_ids"
    private const val BLOCKED_KEY = "blocked_peer_ids"
    private const val PEOPLE_PREFS = "nearer_people"
    private const val PEOPLE_KEY = "saved_nearer_ids"
    private const val MAX_REQUESTS = 100

    fun pending(context: Context): List<ChatPrivacyPolicy.ContactRequest> =
        loadAll(context)
            .filter { it.state == ChatPrivacyPolicy.RequestState.PENDING }
            .sortedByDescending { it.createdAtMillis }

    fun acceptedPeerIds(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(ACCEPTED_KEY, emptySet()).orEmpty()
            .mapNotNull(NeaRerIdentity::normalize)
            .toSet()

    fun isDeclinedOrBlocked(context: Context, peerId: String?): Boolean {
        val normalized = NeaRerIdentity.normalize(peerId) ?: return true
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val blocked = prefs.getStringSet(BLOCKED_KEY, emptySet()).orEmpty()
        if (BlockedPeerPolicy.isBlocked(normalized, blocked)) return true
        return loadAll(context).any {
            NeaRerIdentity.normalize(it.peerId) == normalized &&
                it.state in setOf(
                    ChatPrivacyPolicy.RequestState.DECLINED,
                    ChatPrivacyPolicy.RequestState.BLOCKED
                )
        }
    }

    /**
     * This gate is deliberately checked inside upsert too; callers cannot create
     * requests for an unverified, already trusted, declined, or blocked peer.
     */
    fun shouldCreateRequest(context: Context, peerId: String?): Boolean {
        val normalized = NeaRerIdentity.normalize(peerId) ?: return false
        val all = loadAll(context)
        if (all.any {
                NeaRerIdentity.normalize(it.peerId) == normalized &&
                    it.state in setOf(
                        ChatPrivacyPolicy.RequestState.DECLINED,
                        ChatPrivacyPolicy.RequestState.BLOCKED
                    )
            }) return false

        // A manually saved NeaRer ID is only an address-book entry, not consent
        // to bypass the first-message request. Only an explicitly accepted request
        // suppresses a new request; cryptographic pinning is checked separately.
        val trusted = acceptedPeerIds(context)
        val blocked = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(BLOCKED_KEY, emptySet()).orEmpty()
        val verified = TrustedPeerKeyStore.hasPinnedPeer(context, normalized)
        return ChatPrivacyPolicy.shouldCreateContactRequest(normalized, verified, trusted, blocked)
    }

    @Synchronized
    fun upsert(
        context: Context,
        peerId: String?,
        displayName: String
    ): ChatPrivacyPolicy.ContactRequest? {
        val normalized = NeaRerIdentity.normalize(peerId) ?: return null
        val all = loadAll(context).toMutableList()
        val existing = all.firstOrNull {
            NeaRerIdentity.normalize(it.peerId) == normalized &&
                it.state == ChatPrivacyPolicy.RequestState.PENDING
        }
        if (existing != null) return existing
        if (!shouldCreateRequest(context, normalized)) return null

        val request = ChatPrivacyPolicy.ContactRequest(
            peerId = normalized,
            displayName = ChatPrivacyPolicy.normalizeDisplayName(displayName),
            createdAtMillis = System.currentTimeMillis()
        )
        all.removeAll { NeaRerIdentity.normalize(it.peerId) == normalized }
        all.add(request)
        return request.takeIf { saveAll(context, all.takeLast(MAX_REQUESTS)) }
    }

    @Synchronized
    fun accept(context: Context, peerId: String?): Boolean {
        val normalized = NeaRerIdentity.normalize(peerId) ?: return false
        val all = loadAll(context).toMutableList()
        val index = all.indexOfFirst {
            NeaRerIdentity.normalize(it.peerId) == normalized &&
                it.state == ChatPrivacyPolicy.RequestState.PENDING
        }
        if (index < 0) return false
        all[index] = ChatPrivacyPolicy.transitionRequest(
            all[index], ChatPrivacyPolicy.RequestState.ACCEPTED
        ) ?: return false

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val accepted = acceptedPeerIds(context) + normalized
        // The accepted identity and request state change together.
        if (!prefs.edit()
                .putStringSet(ACCEPTED_KEY, accepted)
                .putString(REQUESTS_KEY, encode(all))
                .commit()) return false

        // Keep the shared NeaRer people directory in step with an explicit
        // first-contact acceptance; the person remains saved when offline.
        NeaRerPeopleDirectory.savePerson(context, normalized, all[index].displayName)
        val people = context.getSharedPreferences(PEOPLE_PREFS, Context.MODE_PRIVATE)
        val saved = people.getStringSet(PEOPLE_KEY, emptySet()).orEmpty() + normalized
        people.edit().putStringSet(PEOPLE_KEY, saved).apply()
        return true
    }

    @Synchronized
    fun decline(context: Context, peerId: String?): Boolean =
        transition(context, peerId, ChatPrivacyPolicy.RequestState.DECLINED)

    @Synchronized
    fun block(context: Context, peerId: String?): Boolean {
        val normalized = NeaRerIdentity.normalize(peerId) ?: return false
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val all = loadAll(context).toMutableList()
        val index = all.indexOfFirst {
            NeaRerIdentity.normalize(it.peerId) == normalized &&
                it.state == ChatPrivacyPolicy.RequestState.PENDING
        }
        if (index >= 0) {
            all[index] = ChatPrivacyPolicy.transitionRequest(
                all[index], ChatPrivacyPolicy.RequestState.BLOCKED
            ) ?: return false
        }
        val blocked = BlockedPeerPolicy.add(
            normalized, prefs.getStringSet(BLOCKED_KEY, emptySet()).orEmpty()
        )
        return prefs.edit()
            .putStringSet(BLOCKED_KEY, blocked)
            .putString(REQUESTS_KEY, encode(all))
            .commit()
    }

    private fun transition(
        context: Context,
        peerId: String?,
        next: ChatPrivacyPolicy.RequestState
    ): Boolean {
        val normalized = NeaRerIdentity.normalize(peerId) ?: return false
        val all = loadAll(context).toMutableList()
        val index = all.indexOfFirst {
            NeaRerIdentity.normalize(it.peerId) == normalized &&
                it.state == ChatPrivacyPolicy.RequestState.PENDING
        }
        if (index < 0) return false
        all[index] = ChatPrivacyPolicy.transitionRequest(all[index], next) ?: return false
        return saveAll(context, all)
    }

    private fun loadAll(context: Context): List<ChatPrivacyPolicy.ContactRequest> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(REQUESTS_KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val peerId = NeaRerIdentity.normalize(item.optString("peerId"))
                    ?: return@mapNotNull null
                val state = runCatching {
                    ChatPrivacyPolicy.RequestState.valueOf(item.optString("state"))
                }.getOrNull() ?: return@mapNotNull null
                val createdAt = item.optLong("createdAtMillis", -1L)
                if (createdAt < 0L) return@mapNotNull null
                ChatPrivacyPolicy.ContactRequest(
                    peerId,
                    ChatPrivacyPolicy.normalizeDisplayName(item.optString("displayName")),
                    createdAt,
                    state
                )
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
            val peerId = NeaRerIdentity.normalize(request.peerId) ?: return@forEach
            if (request.createdAtMillis < 0L) return@forEach
            array.put(JSONObject()
                .put("peerId", peerId)
                .put("displayName", ChatPrivacyPolicy.normalizeDisplayName(request.displayName))
                .put("createdAtMillis", request.createdAtMillis)
                .put("state", request.state.name))
        }
        return array.toString()
    }
}
