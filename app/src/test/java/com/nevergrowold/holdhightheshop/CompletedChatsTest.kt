package com.nevergrowold.holdhightheshop

import android.app.Application
import android.content.Intent
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.nevergrowold.holdhightheshop.data.AppRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/**
 * A finished deal closes its chat: it leaves Chats -> Active, shows only under
 * Chats -> Completed (with its own pills), and the thread becomes read-only.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CompletedChatsTest {

    private lateinit var app: Application
    private lateinit var buyerUid: String
    private lateinit var ownerUid: String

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

    private fun listing(id: String, type: Int) = Listing(
        id = id,
        title = if (type == 1) "CONAHS Lab Coat" else "Casio fx-991EX",
        price = if (type == 1) 30 else 850,
        program = "CITCS",
        condition = 0,
        type = type,
        description = "Clean",
        seller = AppRepository.userByUid(ownerUid)!!,
        meetup = "UC Main Library",
        maxDays = 14,
        ownerUid = ownerUid,
    ).also { AppRepository.addTestListing(it) }

    @Test
    fun saleChatClosesOnlyAfterHandover_andIsFiledAsSoldOrBought() {
        val item = listing("lst_sale", type = 0)
        asBuyer()
        val req = UserState.submitRequest(item, "UC Main Library", "", System.currentTimeMillis() + 3_600_000L)
        UserState.appendChatMessage(
            UserState.threadFor(item.id, ownerUid).threadId,
            UserState.ChatMessage(text = "Is it still available?"),
        )

        asOwner()
        UserState.accept(req)
        val thread = UserState.threadFor(item.id, buyerUid)
        assertNull("accepted but not handed over: chat stays active", UserState.completedDealFor(thread))

        UserState.handOver(item, Exchange.PROOF_CODE)
        assertEquals(Exchange.SOLD, UserState.completedDealFor(thread)?.kind)

        asBuyer()
        assertEquals(Exchange.BOUGHT, UserState.completedDealFor(UserState.threadFor(item.id, ownerUid))?.kind)
    }

    @Test
    fun loanChatStaysOpenDuringTheLoanAndClosesOnReturn() {
        val coat = listing("lst_loan", type = 1)
        asBuyer()
        val req = UserState.submitRequest(coat, "UC Main Library", "", System.currentTimeMillis() + 3_600_000L, days = 3)

        asOwner()
        UserState.accept(req)
        UserState.handOver(coat, Exchange.PROOF_CODE)
        val thread = UserState.threadFor(coat.id, buyerUid)
        assertNull("item is out on loan: chat must stay open for extensions", UserState.completedDealFor(thread))

        UserState.markReturned(coat, keepOpen = false)
        assertEquals(Exchange.LENT, UserState.completedDealFor(thread)?.kind)
    }

    @Test
    fun closedThreadHidesComposerAndRefusesNewMessages() {
        val item = listing("lst_closed", type = 0)
        asBuyer()
        val req = UserState.submitRequest(item, "UC Main Library", "", System.currentTimeMillis() + 3_600_000L)
        asOwner()
        UserState.accept(req)
        UserState.handOver(item, Exchange.PROOF_CODE)
        val thread = UserState.threadFor(item.id, buyerUid)
        assertNotNull(UserState.completedDealFor(thread))

        val chat = Robolectric.buildActivity(
            ChatThreadActivity::class.java,
            Intent(app, ChatThreadActivity::class.java).putExtra(ChatThreadActivity.EXTRA_THREAD_ID, thread.threadId),
        ).setup().get()
        ShadowLooper.idleMainLooper()

        assertEquals(View.VISIBLE, chat.findViewById<View>(R.id.threadClosedBar).visibility)
        assertEquals(View.GONE, chat.findViewById<View>(R.id.inputMessage).visibility)
        assertEquals(View.GONE, chat.findViewById<View>(R.id.btnAttach).visibility)

        val before = UserState.chatMessages(thread.threadId).size
        chat.findViewById<EditText>(R.id.inputMessage).setText("one more thing")
        chat.sendMessage(chat.findViewById(R.id.btnSend))
        assertEquals(before, UserState.chatMessages(thread.threadId).size)
    }

    @Test
    fun chatsTabListsClosedChatsOnlyUnderCompleted_withTheirOwnPills() {
        val sold = listing("lst_done", type = 0)
        val open = listing("lst_open", type = 0)
        asBuyer()
        val doneReq = UserState.submitRequest(sold, "UC Main Library", "", System.currentTimeMillis() + 3_600_000L)
        UserState.submitRequest(open, "UC Main Library", "", System.currentTimeMillis() + 3_600_000L)
        UserState.appendChatMessage(UserState.threadFor(sold.id, ownerUid).threadId, UserState.ChatMessage(text = "Deal?"))
        UserState.appendChatMessage(UserState.threadFor(open.id, ownerUid).threadId, UserState.ChatMessage(text = "Still there?"))
        asOwner()
        UserState.accept(doneReq)
        UserState.handOver(sold, Exchange.PROOF_CODE)
        asBuyer()

        val main = Robolectric.buildActivity(
            MainActivity::class.java,
            Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_NAV_TAB, MainActivity.TAB_CHATS),
        ).setup().get()
        ShadowLooper.idleMainLooper()
        val list = main.findViewById<LinearLayout>(R.id.chatsList)
        fun shownTitles() = (0 until list.childCount).map {
            list.getChildAt(it).findViewById<TextView>(R.id.chatListingMeta).text.toString()
        }

        // Active: only the open deal; the finished one has left.
        assertEquals(1, list.childCount)
        assertEquals(true, shownTitles().single().endsWith(open.title))
        assertEquals("1", main.findViewById<TextView>(R.id.chatTabCompletedCount).text.toString())

        // Completed: only the finished deal, badged with what happened.
        main.findViewById<View>(R.id.chatTabCompleted).performClick()
        ShadowLooper.idleMainLooper()
        assertEquals(View.VISIBLE, main.findViewById<View>(R.id.chatCompletedFilters).visibility)
        assertEquals(View.GONE, main.findViewById<View>(R.id.chatActiveFilters).visibility)
        assertEquals(1, list.childCount)
        assertEquals(true, shownTitles().single().endsWith(sold.title))
        assertEquals(
            main.getString(R.string.badge_bought),
            list.getChildAt(0).findViewById<TextView>(R.id.chatRoleBadge).text.toString(),
        )

        // Completed pills: Swapping hides it, Buying & borrowing shows it.
        main.findViewById<View>(R.id.completedFilterSwaps).performClick()
        ShadowLooper.idleMainLooper()
        assertEquals(0, list.childCount)
        assertEquals(View.VISIBLE, main.findViewById<View>(R.id.chatsEmpty).visibility)
        main.findViewById<View>(R.id.completedFilterGetting).performClick()
        ShadowLooper.idleMainLooper()
        assertEquals(1, list.childCount)
    }
}
