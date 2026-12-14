package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NearerRoomsPolicyTest {
    private val activeRoom = NearerRoomRecord(
        id = "room-1",
        slug = "ikoton-community",
        name = "Ikotun Community",
        kind = NearerRoomKind.LOCATION,
        status = NearerRoomStatus.ACTIVE
    )

    @Test
    fun publicRoomJoiningIsFreeAndDoesNotRequireMembershipApproval() {
        assertTrue(NearerRoomsPolicy.canJoin(activeRoom, null))
        assertFalse(NearerRoomsPolicy.canJoin(activeRoom.copy(isPublic = false), null))
        assertFalse(NearerRoomsPolicy.canJoin(activeRoom.copy(status = NearerRoomStatus.SUSPENDED), null))
    }

    @Test
    fun bannedMembersCannotJoinOrSpeak() {
        val banned = NearerRoomMember("user-1", NearerRoomRole.MEMBER, NearerRoomMemberStatus.BANNED)
        assertFalse(NearerRoomsPolicy.canJoin(activeRoom, banned))
        assertFalse(NearerRoomsPolicy.canSpeak(activeRoom, banned, null))
    }

    @Test
    fun ordinaryMembersCanSpeakWithoutHostPermissionQueue() {
        val member = NearerRoomMember("user-1", NearerRoomRole.MEMBER)
        assertTrue(NearerRoomsPolicy.canSpeak(activeRoom, member, null))
    }

    @Test
    fun roomModerationDoesNotGrantOrdinaryMembersRoomAdministration() {
        assertFalse(NearerRoomsPolicy.canManageRoom(NearerRoomMember("u", NearerRoomRole.MEMBER)))
        assertFalse(NearerRoomsPolicy.canModerateRoom(NearerRoomMember("u", NearerRoomRole.MEMBER)))
        assertTrue(NearerRoomsPolicy.canModerateRoom(NearerRoomMember("m", NearerRoomRole.MODERATOR)))
        assertTrue(NearerRoomsPolicy.canManageRoom(NearerRoomMember("a", NearerRoomRole.ADMIN)))
    }

    @Test
    fun paidCreationEntitlementIsSeparateFromFreeJoining() {
        assertFalse(NearerRoomsPolicy.canCreateMemberRoom(NearerRoomEntitlement(), "Lagos Tech"))
        assertTrue(NearerRoomsPolicy.canCreateMemberRoom(NearerRoomEntitlement(roomCreationActive = true), "Lagos Tech"))
        assertTrue(NearerRoomsPolicy.canJoin(activeRoom, null))
    }

    @Test
    fun multiRoomCreationRequiresTheAdditionalEntitlement() {
        val base = NearerRoomEntitlement(roomCreationActive = true)
        assertTrue(NearerRoomsPolicy.canCreateAdditionalRoom(base, 0, "First Room"))
        assertFalse(NearerRoomsPolicy.canCreateAdditionalRoom(base, 1, "Second Room"))
        assertTrue(NearerRoomsPolicy.canCreateAdditionalRoom(base.copy(multiRoomActive = true), 1, "Second Room"))
    }

    @Test
    fun officialBadgeRequiresIdentityApprovalAndPayment() {
        val paidButUnverified = NearerRoomOrganisation(
            "owner", NearerRoomOrganisationType.CHURCH,
            NearerRoomVerificationStatus.PENDING, registrationPaid = true
        )
        val verifiedButUnpaid = paidButUnverified.copy(
            verificationStatus = NearerRoomVerificationStatus.APPROVED,
            registrationPaid = false
        )
        val approved = paidButUnverified.copy(
            verificationStatus = NearerRoomVerificationStatus.APPROVED,
            registrationPaid = true
        )
        assertFalse(NearerRoomsPolicy.canPublishOfficialOrganisationRoom(paidButUnverified))
        assertFalse(NearerRoomsPolicy.canPublishOfficialOrganisationRoom(verifiedButUnpaid))
        assertTrue(NearerRoomsPolicy.canPublishOfficialOrganisationRoom(approved))
        assertTrue(NearerRoomsPolicy.canShowVerifiedBadge(approved))
    }

    @Test
    fun officialBroadcastDoesNotSilentlyBecomeAnOpenMicrophoneSession() {
        val member = NearerRoomMember("user-1", NearerRoomRole.MEMBER)
        val broadcast = NearerRoomLiveSession(
            NearerRoomLiveMode.OFFICIAL_VIDEO_BROADCAST,
            NearerRoomLiveStatus.LIVE
        )
        val qa = NearerRoomLiveSession(
            NearerRoomLiveMode.INTERACTIVE_Q_AND_A,
            NearerRoomLiveStatus.LIVE
        )
        assertFalse(NearerRoomsPolicy.canSpeak(activeRoom, member, broadcast))
        assertTrue(NearerRoomsPolicy.canSpeakInInteractiveSession(activeRoom, member, qa))
    }

    @Test
    fun personalMuteDoesNotChangeTheRoomWideSpeakingPolicy() {
        val muted = NearerRoomMember("user-1", NearerRoomRole.MEMBER, NearerRoomMemberStatus.MUTED)
        assertFalse(NearerRoomsPolicy.canSpeak(activeRoom, muted, null))
        assertTrue(NearerRoomsPolicy.canSpeak(activeRoom, NearerRoomMember("user-2", NearerRoomRole.MEMBER), null))
    }

    @Test
    fun roomNamesAreNormalizedAndBounded() {
        assertEquals("Lagos Tech", NearerRoomsPolicy.normalizeRoomName("  Lagos   Tech "))
        assertTrue(NearerRoomsPolicy.isValidRoomName("Ikotun Football"))
        assertFalse(NearerRoomsPolicy.isValidRoomName("ab"))
        assertFalse(NearerRoomsPolicy.isValidRoomName("   "))
        assertFalse(NearerRoomsPolicy.isValidRoomName("___"))
    }

    @Test
    fun campaignsNeedApprovalPaymentAndAnActiveTimeWindow() {
        val campaign = NearerRoomCampaign(
            NearerRoomCampaignStatus.ACTIVE,
            approved = true,
            paid = true,
            startsAtMillis = 100,
            endsAtMillis = 200
        )
        assertTrue(NearerRoomsPolicy.canPromoteRoom(campaign, 150))
        assertFalse(NearerRoomsPolicy.canPromoteRoom(campaign, 99))
        assertFalse(NearerRoomsPolicy.canPromoteRoom(campaign, 200))
        assertFalse(NearerRoomsPolicy.canPromoteRoom(campaign.copy(approved = false), 150))
        assertFalse(NearerRoomsPolicy.canPromoteRoom(campaign.copy(paid = false), 150))
    }

    @Test
    fun curatedDirectoryCoversMainCommunityTypesAndLocations() {
        assertTrue(NearerRoomsCatalogue.categories.contains("Education"))
        assertTrue(NearerRoomsCatalogue.categories.contains("Faith & Spirituality"))
        assertTrue(NearerRoomsCatalogue.languageRooms.contains("Nigerian Pidgin"))
        assertTrue(NearerRoomsCatalogue.locationLevels.contains("Neighbourhood"))
    }
}
