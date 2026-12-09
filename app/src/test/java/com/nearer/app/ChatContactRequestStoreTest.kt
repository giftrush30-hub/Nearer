package com.nearer.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatContactRequestStoreTest {
    private lateinit var context: Context

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("nearer_chat_inbox", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("nearer_people", Context.MODE_PRIVATE).edit().clear().commit()
        clearPeerPins()
        pin(PEER)
    }

    @After fun tearDown() {
        context.getSharedPreferences("nearer_chat_inbox", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("nearer_people", Context.MODE_PRIVATE).edit().clear().commit()
        clearPeerPins()
    }

    @Test fun upsertRequiresPinnedIdentityAndSanitizesDisplayName() {
        val unpinned = "23456789ABCE"
        assertFalse(ChatContactRequestStore.shouldCreateRequest(context, unpinned))
        assertNull(ChatContactRequestStore.upsert(context, unpinned, "Unverified"))
        assertNotNull(ChatContactRequestStore.upsert(context, PEER, "  Ada\n Lovelace  "))
        assertEquals("Ada Lovelace", ChatContactRequestStore.pending(context).single().displayName)
    }

    @Test fun manuallySavedIdDoesNotBypassFirstMessageRequest() {
        context.getSharedPreferences("nearer_people", Context.MODE_PRIVATE).edit()
            .putStringSet("saved_nearer_ids", setOf(PEER)).commit()
        assertTrue(ChatContactRequestStore.shouldCreateRequest(context, PEER))
        assertNotNull(ChatContactRequestStore.upsert(context, PEER, "Ada"))
    }

    @Test fun duplicatePendingRequestDoesNotCreateAnotherCardOrReplaceName() {
        val first = ChatContactRequestStore.upsert(context, PEER, "Ada")
        val second = ChatContactRequestStore.upsert(context, PEER, "Different name")
        assertNotNull(first)
        assertEquals(first, second)
        assertEquals(1, ChatContactRequestStore.pending(context).size)
        assertEquals("Ada", ChatContactRequestStore.pending(context).single().displayName)
    }

    @Test fun acceptPersistsStateAndAddsPeerToTrustedPeople() {
        assertNotNull(ChatContactRequestStore.upsert(context, PEER, "Ada"))
        assertTrue(ChatContactRequestStore.accept(context, PEER.lowercase()))
        assertTrue(ChatContactRequestStore.pending(context).isEmpty())
        assertEquals(setOf(PEER), ChatContactRequestStore.acceptedPeerIds(context))
        assertTrue(context.getSharedPreferences("nearer_people", Context.MODE_PRIVATE)
            .getStringSet("saved_nearer_ids", emptySet()).orEmpty().contains(PEER))
        assertFalse(ChatContactRequestStore.shouldCreateRequest(context, PEER))
        assertFalse(ChatContactRequestStore.accept(context, PEER))
    }

    @Test fun declineIsDurableAndDoesNotImmediatelyReopenRequest() {
        assertNotNull(ChatContactRequestStore.upsert(context, PEER, "Ada"))
        assertTrue(ChatContactRequestStore.decline(context, PEER))
        assertTrue(ChatContactRequestStore.pending(context).isEmpty())
        assertFalse(ChatContactRequestStore.shouldCreateRequest(context, PEER))
        assertTrue(ChatContactRequestStore.isDeclinedOrBlocked(context, PEER))
        assertNull(ChatContactRequestStore.upsert(context, PEER, "Ada again"))
        assertFalse(ChatContactRequestStore.decline(context, PEER))
    }

    @Test fun blockAndRequestStateCommitTogether() {
        assertNotNull(ChatContactRequestStore.upsert(context, PEER, "Ada"))
        assertTrue(ChatContactRequestStore.block(context, PEER))
        val blocked = context.getSharedPreferences("nearer_chat_inbox", Context.MODE_PRIVATE)
            .getStringSet("blocked_peer_ids", emptySet()).orEmpty()
        assertTrue(BlockedPeerPolicy.isBlocked(PEER.lowercase(), blocked))
        assertTrue(ChatContactRequestStore.pending(context).isEmpty())
        assertFalse(ChatContactRequestStore.shouldCreateRequest(context, PEER))
        assertTrue(ChatContactRequestStore.isDeclinedOrBlocked(context, PEER))
        assertNull(ChatContactRequestStore.upsert(context, PEER, "Ada again"))
    }

    @Test fun malformedAndUntrustedIdentitiesCannotCreateRequests() {
        assertFalse(ChatContactRequestStore.shouldCreateRequest(context, "endpoint-session"))
        assertFalse(ChatContactRequestStore.shouldCreateRequest(context, "23456789ABCI"))
        assertNull(ChatContactRequestStore.upsert(context, "endpoint-session", "Unknown"))
    }

    private fun clearPeerPins() {
        context.getSharedPreferences("nearer_local", Context.MODE_PRIVATE).edit()
            .remove("nearby_peer_key_pins")
            .remove("nearby_peer_encryption_key_pins")
            .remove("nearby_peer_binding_sequences")
            .commit()
    }

    private fun pin(id: String) {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"))
        val signing = generator.generateKeyPair().public.encoded
        val encryption = generator.generateKeyPair().public.encoded
        assertEquals(
            TrustedPeerKeyStore.Result.FIRST_SEEN,
            TrustedPeerKeyStore.checkAndPin(context, id, signing, encryption)
        )
        assertTrue(TrustedPeerKeyStore.hasPinnedPeer(context, id))
    }

    private companion object {
        const val PEER = "23456789ABCD"
    }
}
