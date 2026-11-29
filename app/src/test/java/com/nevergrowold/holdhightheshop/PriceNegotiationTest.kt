package com.nevergrowold.holdhightheshop

import android.app.Application
import android.content.Intent
import android.view.View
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
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowLooper

/** Buyer/borrower price offers in chat; the seller/lender confirms; never above listed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PriceNegotiationTest {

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

    private fun listing(id: String, type: Int, price: Int) = Listing(
        id = id, title = "Item $id", price = price, program = "CITCS", condition = 0, type = type,
        description = "Clean", seller = AppRepository.userByUid(ownerUid)!!, meetup = "UC Main Library",
        maxDays = 14, ownerUid = ownerUid,
    ).also { AppRepository.addTestListing(it) }

    private fun threadId(listingId: String) = ChatThread.idFor(listingId, buyerUid)

    private fun pendingOffer(listingId: String) = UserState.chatMessages(threadId(listingId))
        .mapNotNull { it.proposal }
        .last { it.proposalType == ProposalType.PRICE_OFFER }

    @Test
    fun saleOffer_isCappedAtListed_confirmedBySeller_andCarriedToTheReceipt() {
        val calc = listing("lst_calc", type = 0, price = 850)
        asBuyer()
        UserState.submitRequest(calc, "UC Main Library", "", System.currentTimeMillis() + 3_600_000L)
        UserState.threadFor(calc.id, ownerUid)
        val req = AppRepository.negotiableRequestFor(calc)
        assertNotNull("buyer with a live request can negotiate", req)

        assertEquals(AppRepository.PriceOfferCheck.AboveListed(850), AppRepository.checkPriceOffer(calc, req!!, 900))
        assertEquals(AppRepository.PriceOfferCheck.NotLower(850), AppRepository.checkPriceOffer(calc, req, 850))
        assertNull("offers above the listed price are refused", AppRepository.proposePriceOffer(threadId(calc.id), calc, 900, ""))
        assertNotNull(AppRepository.proposePriceOffer(threadId(calc.id), calc, 700, "Student budget"))

        val offer = pendingOffer(calc.id)
        assertEquals(850, offer.oldPricePesos)
        assertEquals(700, offer.newPricePesos)
        assertFalse("the buyer cannot approve their own offer",
            UserState.respondToProposal(threadId(calc.id), offer.proposalId, ProposalStatus.ACCEPTED))

        asOwner()
        assertNull("sellers don't negotiate on their own listing", AppRepository.negotiableRequestFor(calc))
        assertTrue(UserState.respondToProposal(threadId(calc.id), offer.proposalId, ProposalStatus.ACCEPTED))
        val updated = AppRepository.allRequests().first { it.id == req.id }
        assertEquals(700, updated.agreedPrice)
        assertTrue(UserState.chatMessages(threadId(calc.id)).any { it.systemTitle == AppRepository.SYSTEM_TITLE_PRICE_UPDATED })

        UserState.accept(updated)
        UserState.handOver(calc, Exchange.PROOF_CODE)
        assertEquals(700, Listings.completed().first { it.listingId == calc.id }.price)
    }

    @Test
    fun loanOffer_isPerDay_andTheNegotiatedRateDrivesTheTotal() {
        val coat = listing("lst_coat", type = 1, price = 30)
        asBuyer()
        UserState.submitRequest(coat, "UC Main Library", "", System.currentTimeMillis() + 3_600_000L, days = 3)
        UserState.threadFor(coat.id, ownerUid)
        val req = AppRepository.negotiableRequestFor(coat)!!
        assertEquals(30, AppRepository.unitPriceOf(coat, req))
        assertEquals(AppRepository.PriceOfferCheck.AboveListed(30), AppRepository.checkPriceOffer(coat, req, 31))
        AppRepository.proposePriceOffer(threadId(coat.id), coat, 25, "")
        assertEquals(3, pendingOffer(coat.id).priceDays)

        asOwner()
        assertTrue(UserState.respondToProposal(threadId(coat.id), pendingOffer(coat.id).proposalId, ProposalStatus.ACCEPTED))
        val updated = AppRepository.allRequests().first { it.id == req.id }
        assertEquals(75, updated.agreedPrice)

        UserState.accept(updated)
        UserState.handOver(coat, Exchange.PROOF_CODE)
        asBuyer()
        assertNull("a loan already handed over is past negotiation", AppRepository.negotiableRequestFor(coat))
        asOwner()
        UserState.markReturned(coat, keepOpen = false)
        assertEquals(75, Listings.completed().first { it.listingId == coat.id }.price)
    }

    @Test
    fun swapsAndFreeItemsHaveNoPriceToNegotiate() {
        val swap = listing("lst_swap", type = 2, price = 0)
        val free = listing("lst_free", type = 0, price = 0)
        asBuyer()
        UserState.submitRequest(free, "UC Main Library", "", System.currentTimeMillis() + 3_600_000L)
        assertNull(AppRepository.negotiableRequestFor(swap))
        assertNull(AppRepository.negotiableRequestFor(free))
    }

    @Test
    fun chatPlusMenuShowsNegotiateOnlyToTheBuyer() {
        val calc = listing("lst_menu", type = 0, price = 850)
        asBuyer()
        UserState.submitRequest(calc, "UC Main Library", "", System.currentTimeMillis() + 3_600_000L)
        val thread = UserState.threadFor(calc.id, ownerUid)

        fun negotiateRowVisibility(): Int {
            val chat = Robolectric.buildActivity(
                ChatThreadActivity::class.java,
                Intent(app, ChatThreadActivity::class.java).putExtra(ChatThreadActivity.EXTRA_THREAD_ID, thread.threadId),
            ).setup().get()
            chat.openChatActions(chat.findViewById(R.id.btnAttach))
            ShadowLooper.idleMainLooper()
            return ShadowDialog.getLatestDialog()!!.findViewById<View>(R.id.actionNegotiatePrice).visibility
        }

        assertEquals(View.VISIBLE, negotiateRowVisibility())
        asOwner()
        assertEquals(View.GONE, negotiateRowVisibility())
    }
}
