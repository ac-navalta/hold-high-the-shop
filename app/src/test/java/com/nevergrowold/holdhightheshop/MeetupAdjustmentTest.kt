package com.nevergrowold.holdhightheshop

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.nevergrowold.holdhightheshop.data.AppRepository
import com.nevergrowold.holdhightheshop.data.ChatThread
import com.nevergrowold.holdhightheshop.data.ProposalStatus
import com.nevergrowold.holdhightheshop.data.ProposalType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Meetup place/time suggestions: either student suggests, the other confirms, before handover. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MeetupAdjustmentTest {

    private lateinit var app: Application
    private lateinit var ownerUid: String
    private lateinit var buyerUid: String

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        Listings.reset()
        ownerUid = asOwner()
        buyerUid = asBuyer()
    }

    @After
    fun tearDown() {
        Listings.reset()
    }

    private fun asOwner(): String = AppRepository.seedVerifiedTestSession(
        app, "paolo.mendoza@students.uc-bcf.edu.ph", "Paolo Mendoza", "CITCS", "3rd Year",
    ).uid

    private fun asBuyer(): String = AppRepository.seedVerifiedTestSession(app).uid

    private fun listing(id: String) = Listing(
        id = id, title = "Calculator", price = 850, program = "CITCS", condition = 0, type = 0,
        description = "Clean", seller = AppRepository.userByUid(ownerUid)!!, meetup = "UC Main Library",
        ownerUid = ownerUid,
    ).also { AppRepository.addTestListing(it) }

    @Test
    fun ownerSuggestsAnotherTimeOnAPendingRequest_buyerConfirms() {
        val item = listing("lst_time")
        asBuyer()
        val meet = System.currentTimeMillis() + 6 * 3_600_000L
        UserState.submitRequest(item, "UC Main Library", "", meet)
        val threadId = ChatThread.idFor(item.id, buyerUid)
        UserState.threadFor(item.id, ownerUid)

        asOwner()
        val req = AppRepository.liveRequestFor(item.id, buyerUid)
        assertNotNull("a pending request can be adjusted", req)
        val later = meet + 2 * 3_600_000L
        UserState.proposeMeetupChange(threadId, item, req!!, req.meetup, req.meetupNote, later, "Class until 3")
        val proposal = UserState.chatMessages(threadId).mapNotNull { it.proposal }.last()
        assertEquals(ProposalType.MEETUP_CHANGE, proposal.proposalType)
        assertFalse("the proposer can't confirm their own suggestion",
            UserState.respondToProposal(threadId, proposal.proposalId, ProposalStatus.ACCEPTED))

        asBuyer()
        assertTrue(UserState.respondToProposal(threadId, proposal.proposalId, ProposalStatus.ACCEPTED))
        val updated = AppRepository.allRequests().first { it.id == req.id }
        assertEquals(later, updated.meetMillis)
        assertEquals("UC Main Library", updated.meetup)
    }

    @Test
    fun buyerSuggestsAnotherPlaceOnAnAcceptedDeal_ownerConfirms() {
        val item = listing("lst_place")
        asBuyer()
        val req = UserState.submitRequest(item, "UC Main Library", "", System.currentTimeMillis() + 6 * 3_600_000L)
        val threadId = ChatThread.idFor(item.id, buyerUid)
        UserState.threadFor(item.id, ownerUid)
        asOwner()
        UserState.accept(req)

        asBuyer()
        val live = AppRepository.liveRequestFor(item.id, buyerUid)!!
        UserState.proposeMeetupChange(threadId, item, live, "UC Gymnasium", "Main entrance", live.meetMillis, "")
        val proposal = UserState.chatMessages(threadId).mapNotNull { it.proposal }.last()

        asOwner()
        assertTrue(UserState.respondToProposal(threadId, proposal.proposalId, ProposalStatus.ACCEPTED))
        val updated = AppRepository.allRequests().first { it.id == req.id }
        assertEquals("UC Gymnasium", updated.meetup)
        assertEquals(live.meetMillis, updated.meetMillis)
    }

    @Test
    fun noLiveRequestOrAfterHandover_meansNothingToAdjust() {
        val item = listing("lst_none")
        assertNull(AppRepository.liveRequestFor(item.id, buyerUid))
        asBuyer()
        val req = UserState.submitRequest(item, "UC Main Library", "", System.currentTimeMillis() + 3_600_000L)
        asOwner()
        UserState.accept(req)
        UserState.handOver(item, Exchange.PROOF_CODE)
        assertNull(AppRepository.liveRequestFor(item.id, buyerUid))
    }
}
