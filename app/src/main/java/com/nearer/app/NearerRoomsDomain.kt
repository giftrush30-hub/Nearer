package com.nearer.app

/**
 * Product and authorization vocabulary for NeaRer Rooms.
 * Pure Kotlin: no network or persistence dependencies, so rules stay testable.
 */
internal enum class NearerRoomKind { PLATFORM_COMMUNITY, MEMBER_CREATED, LOCATION, CAMPUS, LANGUAGE, OFFICIAL_ORGANISATION }
internal enum class NearerRoomStatus { DRAFT, PENDING_REVIEW, ACTIVE, SUSPENDED, ARCHIVED }
internal enum class NearerRoomRole { OWNER, ADMIN, MODERATOR, MEMBER }
internal enum class NearerRoomMemberStatus { ACTIVE, MUTED, BANNED, LEFT }
internal enum class NearerRoomVerificationStatus { NOT_REQUIRED, PENDING, APPROVED, REJECTED, EXPIRED }
internal enum class NearerRoomOrganisationType { CHURCH, BRAND, SCHOOL, UNIVERSITY, BUSINESS, NGO, INSTITUTION, OTHER }
internal enum class NearerRoomAudienceScope { NEIGHBOURHOOD, LOCAL_GOVERNMENT, CITY, STATE, COUNTRY, INTERNATIONAL, GLOBAL }
internal enum class NearerRoomLiveMode { OPEN_AUDIO, OFFICIAL_VIDEO_BROADCAST, INTERACTIVE_Q_AND_A }
internal enum class NearerRoomLiveStatus { SCHEDULED, LIVE, ENDED, CANCELLED }
internal enum class NearerRoomCampaignStatus { DRAFT, PENDING_REVIEW, SCHEDULED, ACTIVE, PAUSED, COMPLETED, REJECTED }

internal data class NearerRoomEntitlement(
    val roomCreationActive: Boolean = false,
    val premiumAdminActive: Boolean = false,
    val multiRoomActive: Boolean = false,
    val maxRooms: Int = 1,
    val promotionCredits: Int = 0
)

internal data class NearerRoomRecord(
    val id: String,
    val slug: String,
    val name: String,
    val kind: NearerRoomKind,
    val status: NearerRoomStatus,
    val isPublic: Boolean = true,
    val ownerUserId: String? = null,
    val verifiedOrganisation: Boolean = false,
    val verificationStatus: NearerRoomVerificationStatus = NearerRoomVerificationStatus.NOT_REQUIRED
)

internal data class NearerRoomMember(
    val userId: String,
    val role: NearerRoomRole,
    val status: NearerRoomMemberStatus = NearerRoomMemberStatus.ACTIVE
)

internal data class NearerRoomOrganisation(
    val ownerUserId: String,
    val type: NearerRoomOrganisationType,
    val verificationStatus: NearerRoomVerificationStatus,
    val registrationPaid: Boolean
)

internal data class NearerRoomLiveSession(
    val mode: NearerRoomLiveMode,
    val status: NearerRoomLiveStatus
)

internal data class NearerRoomCampaign(
    val status: NearerRoomCampaignStatus,
    val approved: Boolean,
    val paid: Boolean,
    val startsAtMillis: Long,
    val endsAtMillis: Long
)

internal object NearerRoomsPolicy {
    const val MIN_ROOM_NAME_LENGTH = 3
    const val MAX_ROOM_NAME_LENGTH = 48
    const val MAX_ROOM_DESCRIPTION_LENGTH = 500

    fun normalizeRoomName(value: String): String =
        value.trim().replace(Regex("\\s+"), " ")

    fun isValidRoomName(value: String): Boolean {
        val clean = normalizeRoomName(value)
        if (clean.length !in MIN_ROOM_NAME_LENGTH..MAX_ROOM_NAME_LENGTH) return false
        if (clean.startsWith(".") || clean.startsWith("_")) return false
        return clean.any { it.isLetterOrDigit() }
    }

    /** Public room joining is free. Creation is a separate paid entitlement. */
    fun canJoin(room: NearerRoomRecord, member: NearerRoomMember?): Boolean {
        if (!room.isPublic || room.status != NearerRoomStatus.ACTIVE) return false
        return member?.status != NearerRoomMemberStatus.BANNED
    }

    /**
     * Ordinary public audio rooms have no host-controlled speaker queue.
     * A member speaks immediately after joining; a missing membership row means
     * the join has not completed yet. Broadcast audiences are watch/chat-first.
     */
    fun canSpeak(
        room: NearerRoomRecord,
        member: NearerRoomMember?,
        liveSession: NearerRoomLiveSession?
    ): Boolean {
        if (!canJoin(room, member) || member?.status != NearerRoomMemberStatus.ACTIVE) return false
        if (liveSession?.status == NearerRoomLiveStatus.LIVE &&
            liveSession.mode == NearerRoomLiveMode.OFFICIAL_VIDEO_BROADCAST
        ) return false
        return true
    }

    fun canSpeakInInteractiveSession(
        room: NearerRoomRecord,
        member: NearerRoomMember?,
        liveSession: NearerRoomLiveSession?
    ): Boolean {
        if (!canJoin(room, member) || member?.status != NearerRoomMemberStatus.ACTIVE) return false
        return liveSession?.status == NearerRoomLiveStatus.LIVE &&
            liveSession.mode == NearerRoomLiveMode.INTERACTIVE_Q_AND_A
    }

    fun canManageRoom(member: NearerRoomMember?): Boolean =
        member?.status == NearerRoomMemberStatus.ACTIVE &&
            member.role in setOf(NearerRoomRole.OWNER, NearerRoomRole.ADMIN)

    fun canModerateRoom(member: NearerRoomMember?): Boolean =
        member?.status == NearerRoomMemberStatus.ACTIVE &&
            member.role in setOf(NearerRoomRole.OWNER, NearerRoomRole.ADMIN, NearerRoomRole.MODERATOR)

    /** Members may create additional public rooms only with a valid paid creation entitlement. */
    fun canCreateMemberRoom(entitlement: NearerRoomEntitlement, requestedName: String): Boolean =
        entitlement.roomCreationActive && isValidRoomName(requestedName)

    fun canCreateAdditionalRoom(
        entitlement: NearerRoomEntitlement,
        existingMemberCreatedRooms: Int,
        requestedName: String
    ): Boolean {
        if (!canCreateMemberRoom(entitlement, requestedName) || existingMemberCreatedRooms < 0) return false
        val allowedRooms = if (entitlement.multiRoomActive) entitlement.maxRooms.coerceAtLeast(1) else 1
        return existingMemberCreatedRooms < allowedRooms
    }

    /** Payment alone never substitutes for an organisation identity check. */
    fun canPublishOfficialOrganisationRoom(organisation: NearerRoomOrganisation): Boolean =
        organisation.registrationPaid &&
            organisation.verificationStatus == NearerRoomVerificationStatus.APPROVED

    fun canShowVerifiedBadge(organisation: NearerRoomOrganisation): Boolean =
        organisation.verificationStatus == NearerRoomVerificationStatus.APPROVED

    fun isCampaignDeliverable(campaign: NearerRoomCampaign, nowMillis: Long): Boolean =
        campaign.approved && campaign.paid &&
            campaign.status == NearerRoomCampaignStatus.ACTIVE &&
            nowMillis >= campaign.startsAtMillis && nowMillis < campaign.endsAtMillis

    fun canPromoteRoom(campaign: NearerRoomCampaign, nowMillis: Long): Boolean =
        isCampaignDeliverable(campaign, nowMillis)

    fun canReadRoomMessages(room: NearerRoomRecord, member: NearerRoomMember?): Boolean =
        canJoin(room, member) && member?.status == NearerRoomMemberStatus.ACTIVE
}

/** Curated NeaRer-managed seed catalogue; paid member-created rooms are an additional room family. */
internal object NearerRoomsCatalogue {
    val categories: List<String> = listOf(
        "Education", "Business", "Sports", "Entertainment", "Movies",
        "Music", "Lifestyle", "Everyday Life", "Technology", "Gaming",
        "Faith & Spirituality", "Health & Wellness", "Travel", "Parenting",
        "Relationships", "Careers & Jobs", "Community Help", "Politics & Society",
        "Food & Culture", "Language & Culture", "School & Campus", "Local Communities"
    )

    val languageRooms: List<String> = listOf(
        "English", "Nigerian Pidgin", "Yoruba", "Igbo", "Hausa",
        "Tiv", "Efik", "Edo", "French", "Swahili"
    )

    val locationLevels: List<String> = listOf(
        "Country", "State / Region", "Local Government", "City",
        "Neighbourhood", "Campus"
    )
}
