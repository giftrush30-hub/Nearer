package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NearerRoomsPolicyTest {
    private val activeRoom = NearerRoomRecord(
        id = "room-1", slug = "ikotun-community", name = "Ikotun Community",
        kind = NearerRoomKind.LOCATION, status = NearerRoomStatus.ACTIVE
    )

    @Test fun publicRoomJoiningIsFreeAndDoesNotRequireHostApproval() {
        assertTrue(NearerRoomsPolicy.canJoin(activeRoom, null))
        assertFalse(NearerRoomsPolicy.canJoin(activeRoom.copy(isPublic = false), null))
        assertFalse(NearerRoomsPolicy.canJoin(activeRoom.copy(status = NearerRoomStatus.SUSPENDED), null))
    }

    @Test fun bannedMembersCannotJoinOrSpeak() {
        val banned = NearerRoomMember("user-1", NearerRoomRole.MEMBER, NearerRoomMemberStatus.BANNED)
        assertFalse(NearerRoomsPolicy.canJoin(activeRoom, banned))
        assertFalse(NearerRoomsPolicy.canSpeak(activeRoom, banned, null))
    }

    @Test fun ordinaryJoinedMembersCanSpeakWithoutHostPermissionQueue() {
        val member = NearerRoomMember("user-1", NearerRoomRole.MEMBER)
        assertTrue(NearerRoomsPolicy.canSpeak(activeRoom, member, null))
        assertFalse(NearerRoomsPolicy.canSpeak(activeRoom, null, null))
    }

    @Test fun roomModerationDoesNotGiveOrdinaryMembersAdminPrivileges() {
        assertFalse(NearerRoomsPolicy.canManageRoom(NearerRoomMember("u", NearerRoomRole.MEMBER)))
        assertFalse(NearerRoomsPolicy.canModerateRoom(NearerRoomMember("u", NearerRoomRole.MEMBER)))
        assertTrue(NearerRoomsPolicy.canModerateRoom(NearerRoomMember("m", NearerRoomRole.MODERATOR)))
        assertTrue(NearerRoomsPolicy.canManageRoom(NearerRoomMember("a", NearerRoomRole.ADMIN)))
    }

    @Test fun roomCreationRequiresPaidCreationEntitlementAndValidName() {
        assertFalse(NearerRoomsPolicy.canCreateMemberRoom(NearerRoomEntitlement(), "Lagos Tech"))
        assertTrue(NearerRoomsPolicy.canCreateMemberRoom(NearerRoomEntitlement(roomCreationActive = true), "Lagos Tech"))
        assertFalse(NearerRoomsPolicy.canCreateMemberRoom(NearerRoomEntitlement(roomCreationActive = true), "ab"))
        assertTrue(NearerRoomsPolicy.canJoin(activeRoom, null))
    }

    @Test fun singleAndMultiRoomEntitlementsEnforceTheirRoomLimits() {
        val single = NearerRoomEntitlement(roomCreationActive = true, maxRooms = 1)
        val multi = NearerRoomEntitlement(roomCreationActive = true, multiRoomActive = true, maxRooms = 5)
        assertTrue(NearerRoomsPolicy.canCreateAdditionalRoom(single, 0, "First Room"))
        assertFalse(NearerRoomsPolicy.canCreateAdditionalRoom(single, 1, "Second Room"))
        assertTrue(NearerRoomsPolicy.canCreateAdditionalRoom(multi, 4, "Fifth Room"))
        assertFalse(NearerRoomsPolicy.canCreateAdditionalRoom(multi, 5, "Sixth Room"))
        assertFalse(NearerRoomsPolicy.canCreateAdditionalRoom(NearerRoomEntitlement(), 0, "First Room"))
    }

    @Test fun officialBadgeRequiresBothIdentityApprovalAndPayment() {
        val pending = NearerRoomOrganisation("owner", NearerRoomOrganisationType.CHURCH, NearerRoomVerificationStatus.PENDING, true)
        val unpaid = pending.copy(verificationStatus = NearerRoomVerificationStatus.APPROVED, registrationPaid = false)
        val approved = pending.copy(verificationStatus = NearerRoomVerificationStatus.APPROVED, registrationPaid = true)
        assertFalse(NearerRoomsPolicy.canPublishOfficialOrganisationRoom(pending))
        assertFalse(NearerRoomsPolicy.canPublishOfficialOrganisationRoom(unpaid))
        assertTrue(NearerRoomsPolicy.canPublishOfficialOrganisationRoom(approved))
        assertTrue(NearerRoomsPolicy.canShowVerifiedBadge(approved))
    }

    @Test fun officialBroadcastIsSeparateFromOpenCommunitySpeaking() {
        val member = NearerRoomMember("user-1", NearerRoomRole.MEMBER)
        val broadcast = NearerRoomLiveSession(NearerRoomLiveMode.OFFICIAL_VIDEO_BROADCAST, NearerRoomLiveStatus.LIVE)
        val qa = NearerRoomLiveSession(NearerRoomLiveMode.INTERACTIVE_Q_AND_A, NearerRoomLiveStatus.LIVE)
        assertFalse(NearerRoomsPolicy.canSpeak(activeRoom, member, broadcast))
        assertTrue(NearerRoomsPolicy.canSpeakInInteractiveSession(activeRoom, member, qa))
    }

    @Test fun personalMuteDoesNotChangeOtherMembersSpeakingRights() {
        val muted = NearerRoomMember("user-1", NearerRoomRole.MEMBER, NearerRoomMemberStatus.MUTED)
        assertFalse(NearerRoomsPolicy.canSpeak(activeRoom, muted, null))
        assertTrue(NearerRoomsPolicy.canSpeak(activeRoom, NearerRoomMember("user-2", NearerRoomRole.MEMBER), null))
    }

    @Test fun roomNamesAreNormalizedAndBounded() {
        assertEquals("Lagos Tech", NearerRoomsPolicy.normalizeRoomName("  Lagos   Tech "))
        assertTrue(NearerRoomsPolicy.isValidRoomName("Ikotun Football"))
        assertFalse(NearerRoomsPolicy.isValidRoomName("ab"))
        assertFalse(NearerRoomsPolicy.isValidRoomName("   "))
        assertFalse(NearerRoomsPolicy.isValidRoomName("___"))
    }

    @Test fun campaignsNeedApprovalPaymentAndAnActiveWindow() {
        val campaign = NearerRoomCampaign(NearerRoomCampaignStatus.ACTIVE, true, true, 100, 200)
        assertTrue(NearerRoomsPolicy.canPromoteRoom(campaign, 150))
        assertFalse(NearerRoomsPolicy.canPromoteRoom(campaign, 99))
        assertFalse(NearerRoomsPolicy.canPromoteRoom(campaign, 200))
        assertFalse(NearerRoomsPolicy.canPromoteRoom(campaign.copy(approved = false), 150))
        assertFalse(NearerRoomsPolicy.canPromoteRoom(campaign.copy(paid = false), 150))
    }

    @Test fun curatedDirectoryCoversMainCommunityTypesAndPlaces() {
        assertTrue(NearerRoomsCatalogue.categories.contains("Education"))
        assertTrue(NearerRoomsCatalogue.categories.contains("Faith & Spirituality"))
        assertTrue(NearerRoomsCatalogue.languageRooms.contains("Nigerian Pidgin"))
        assertTrue(NearerRoomsCatalogue.locationLevels.contains("Neighbourhood"))
    }
}
