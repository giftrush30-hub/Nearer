package com.nearer.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * One durable, app-wide directory entry for a person identified by their stable
 * NeaRer ID. Nearby endpoint IDs are deliberately never persisted here.
 */
internal data class NeaRerPerson(
    val peerId: String,
    val displayName: String,
    val avatarId: String?,
    val isSaved: Boolean,
    val isNearby: Boolean,
    val isConnected: Boolean,
    val firstSeenAtMillis: Long,
    val lastSeenAtMillis: Long,
    val lastConnectedAtMillis: Long
)

/** Pure merge rules shared by discovery, Chats, Share and Games. */
internal object NeaRerPeopleDirectoryPolicy {
    /** A discovery advertisement is not authenticated identity; explicit saving requires a live direct handshake. */
    fun maySaveFromNearbyCard(peerId: String?, isDirectlyConnected: Boolean): Boolean =
        isDirectlyConnected && NeaRerIdentity.normalize(peerId) != null

    fun merge(
        existing: NeaRerPerson?,
        peerId: String?,
        displayName: String?,
        nowMillis: Long,
        nearby: Boolean? = null,
        connected: Boolean? = null,
        saveConnection: Boolean = false,
        avatarId: String? = null
    ): NeaRerPerson? {
        val id = NeaRerIdentity.normalize(peerId) ?: return null
        if (nowMillis < 0L) return null
        val name = ChatPrivacyPolicy.normalizeDisplayName(displayName)
        val old = existing?.takeIf { NeaRerIdentity.normalize(it.peerId) == id }
        val isConnected = connected ?: old?.isConnected ?: false
        val isNearby = nearby ?: old?.isNearby ?: false
        return NeaRerPerson(
            peerId = id,
            // A locally saved label (for example, the name from the user's address book)
            // is canonical across departments. Remote profile advertisements must not
            // silently replace it every time the peer is rediscovered or reconnects.
            displayName = if (old?.isSaved == true) old.displayName else if (name == "NeaRer user" && old != null) old.displayName else name,
            avatarId = avatarId?.takeIf { it.isNotBlank() } ?: old?.avatarId,
            isSaved = saveConnection || old?.isSaved == true,
            isNearby = isNearby || isConnected,
            isConnected = isConnected,
            firstSeenAtMillis = old?.firstSeenAtMillis ?: nowMillis,
            lastSeenAtMillis = if (nearby == true || connected == true) nowMillis else old?.lastSeenAtMillis ?: nowMillis,
            lastConnectedAtMillis = if (connected == true) nowMillis else old?.lastConnectedAtMillis ?: 0L
        )
    }

    fun markUnavailable(existing: NeaRerPerson): NeaRerPerson =
        existing.copy(isNearby = false, isConnected = false)

    /** A discovery miss clears nearby only; a lost authenticated endpoint clears both states. */
    fun markEndpointLost(existing: NeaRerPerson, wasConnected: Boolean): NeaRerPerson =
        if (wasConnected) markUnavailable(existing) else existing.copy(isNearby = false)

    /** Adds old saved IDs without overwriting richer records or inventing presence. */
    fun mergeLegacyIds(stored: List<NeaRerPerson>, legacyIds: Set<String>): List<NeaRerPerson> {
        val byId = stored.mapNotNull { person ->
            NeaRerIdentity.normalize(person.peerId)?.let { it to person.copy(peerId = it) }
        }.toMap().toMutableMap()
        legacyIds.forEach { rawId ->
            val id = NeaRerIdentity.normalize(rawId) ?: return@forEach
            if (id !in byId) {
                byId[id] = NeaRerPerson(id, "NeaRer user", null, true, false, false, 0L, 0L, 0L)
            }
        }
        return byId.values.toList()
    }
}

/**
 * Local-only source of truth for saved people across NeaRer departments.
 * Discovery sightings for strangers are temporary; a person enters this
 * directory when the user establishes a connection or explicitly saves them.
 */
internal object NeaRerPeopleDirectory {
    private const val PREFS = "nearer_people"
    private const val KEY = "directory_v1"

    @Synchronized
    fun saved(context: Context): List<NeaRerPerson> = readOrNull(context)
        ?.filter { it.isSaved }
        ?.sortedByDescending { it.lastConnectedAtMillis }
        .orEmpty()

    /** Allows the UI to distinguish an empty directory from unreadable saved data. */
    @Synchronized
    fun storageHealthy(context: Context): Boolean = readOrNull(context) != null

    @Synchronized
    fun find(context: Context, peerId: String?): NeaRerPerson? {
        val id = NeaRerIdentity.normalize(peerId) ?: return null
        return readOrNull(context)?.firstOrNull { it.peerId == id }
    }

    /** Updates presence only for a person already saved; strangers aren't silently added. */
    @Synchronized
    fun recordDiscovery(context: Context, peerId: String?, displayName: String, avatarId: String? = null, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val id = NeaRerIdentity.normalize(peerId) ?: return false
        val entries = readOrNull(context)?.toMutableList() ?: return false
        val index = entries.indexOfFirst { it.peerId == id }
        if (index < 0) return true
        val merged = NeaRerPeopleDirectoryPolicy.merge(entries[index], id, displayName, nowMillis, nearby = true, avatarId = avatarId)
            ?: return false
        entries[index] = merged
        return write(context, entries, persistImmediately = false)
    }

    /** Explicitly saves a stable identity without pretending it is currently online. */
    @Synchronized
    fun savePerson(
        context: Context,
        peerId: String?,
        displayName: String,
        nowMillis: Long = System.currentTimeMillis(),
        avatarId: String? = null
    ): Boolean {
        val id = NeaRerIdentity.normalize(peerId) ?: return false
        val entries = readOrNull(context)?.toMutableList() ?: return false
        val index = entries.indexOfFirst { it.peerId == id }
        val old = entries.getOrNull(index)
        val merged = NeaRerPeopleDirectoryPolicy.merge(
            old, id, displayName, nowMillis, saveConnection = true, avatarId = avatarId
        ) ?: return false
        if (index >= 0) entries[index] = merged else entries.add(merged)
        return write(context, entries)
    }

    /** A successful authenticated connection creates or refreshes the saved person. */
    @Synchronized
    fun recordConnection(
        context: Context,
        peerId: String?,
        displayName: String,
        avatarId: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val id = NeaRerIdentity.normalize(peerId) ?: return false
        val entries = readOrNull(context)?.toMutableList() ?: return false
        val index = entries.indexOfFirst { it.peerId == id }
        val old = entries.getOrNull(index)
        val merged = NeaRerPeopleDirectoryPolicy.merge(
            old, id, displayName, nowMillis, nearby = true, connected = true, saveConnection = true, avatarId = avatarId
        ) ?: return false
        if (index >= 0) entries[index] = merged else entries.add(merged)
        return write(context, entries, persistImmediately = false)
    }

    @Synchronized
    fun markNotNearby(context: Context, peerId: String?): Boolean {
        val id = NeaRerIdentity.normalize(peerId) ?: return false
        val entries = readOrNull(context)?.toMutableList() ?: return false
        val index = entries.indexOfFirst { it.peerId == id }
        if (index < 0) return true
        entries[index] = entries[index].copy(isNearby = false)
        return write(context, entries, persistImmediately = false)
    }

    @Synchronized
    fun markUnavailable(context: Context, peerId: String?): Boolean {
        val id = NeaRerIdentity.normalize(peerId) ?: return false
        val entries = readOrNull(context)?.toMutableList() ?: return false
        val index = entries.indexOfFirst { it.peerId == id }
        if (index < 0) return true
        entries[index] = NeaRerPeopleDirectoryPolicy.markUnavailable(entries[index])
        return write(context, entries, persistImmediately = false)
    }

    @Synchronized
    fun markEndpointLost(context: Context, peerId: String?, wasConnected: Boolean): Boolean {
        val id = NeaRerIdentity.normalize(peerId) ?: return false
        val entries = readOrNull(context)?.toMutableList() ?: return false
        val index = entries.indexOfFirst { it.peerId == id }
        if (index < 0) return true
        entries[index] = NeaRerPeopleDirectoryPolicy.markEndpointLost(entries[index], wasConnected)
        return write(context, entries, persistImmediately = false)
    }

    @Synchronized
    fun forget(context: Context, peerId: String?): Boolean {
        val id = NeaRerIdentity.normalize(peerId) ?: return false
        val entries = readOrNull(context)?.filterNot { it.peerId == id } ?: return false
        return write(context, entries)
    }

    private fun read(context: Context): List<NeaRerPerson> {
        val preferences = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = preferences.getString(KEY, null)
        val stored = if (raw.isNullOrBlank()) emptyList() else {
            // Do not silently turn corrupt storage into an empty directory: a later
            // Save/Remove must fail closed rather than overwrite records we could not read.
            val array = JSONArray(raw)
            (0 until array.length()).map { index ->
                val item = array.optJSONObject(index)
                    ?: throw IllegalStateException("Saved person record $index is not an object.")
                val id = NeaRerIdentity.normalize(item.optString("peerId"))
                    ?: throw IllegalStateException("Saved person record $index has an invalid identity.")
                val firstSeen = item.optLong("firstSeenAtMillis", -1L)
                val lastSeen = item.optLong("lastSeenAtMillis", -1L)
                val lastConnected = item.optLong("lastConnectedAtMillis", 0L)
                if (firstSeen < 0L || lastSeen < 0L || lastConnected < 0L ||
                    !item.optBoolean("isSaved", false)) {
                    throw IllegalStateException("Saved person record $index is incomplete.")
                }
                NeaRerPerson(
                    peerId = id,
                    displayName = ChatPrivacyPolicy.normalizeDisplayName(item.optString("displayName")),
                    avatarId = item.optString("avatarId").takeIf { it.isNotBlank() && it != "null" },
                    isSaved = true,
                    isNearby = item.optBoolean("isNearby", false),
                    isConnected = item.optBoolean("isConnected", false),
                    firstSeenAtMillis = firstSeen,
                    lastSeenAtMillis = lastSeen,
                    lastConnectedAtMillis = lastConnected
                )
            }
        }
        // Legacy IDs must still migrate when directory_v1 has never been written.
        val legacyIds = preferences.getStringSet("saved_nearer_ids", emptySet()).orEmpty()
        return NeaRerPeopleDirectoryPolicy.mergeLegacyIds(stored, legacyIds)
    }

    private fun readOrNull(context: Context): List<NeaRerPerson>? =
        try {
            read(context)
        } catch (_: Exception) {
            null
        }

    private fun write(
        context: Context,
        people: List<NeaRerPerson>,
        persistImmediately: Boolean = true
    ): Boolean {
        val array = JSONArray()
        people.distinctBy { NeaRerIdentity.normalize(it.peerId) }.forEach { person ->
            val id = NeaRerIdentity.normalize(person.peerId) ?: return@forEach
            if (!person.isSaved || person.firstSeenAtMillis < 0L ||
                person.lastSeenAtMillis < 0L || person.lastConnectedAtMillis < 0L) return@forEach
            val item = JSONObject()
                .put("peerId", id)
                .put("displayName", ChatPrivacyPolicy.normalizeDisplayName(person.displayName))
                .put("isSaved", true)
                .put("isNearby", person.isNearby)
                .put("isConnected", person.isConnected)
                .put("firstSeenAtMillis", person.firstSeenAtMillis)
                .put("lastSeenAtMillis", person.lastSeenAtMillis)
                .put("lastConnectedAtMillis", person.lastConnectedAtMillis)
            person.avatarId?.takeIf { it.isNotBlank() }?.let { item.put("avatarId", it) }
            array.put(item)
        }
        return runCatching {
            val editor = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY, array.toString())
            if (persistImmediately) editor.commit() else {
                editor.apply()
                true
            }
        }.getOrDefault(false)
    }
}