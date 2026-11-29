package com.nevergrowold.holdhightheshop

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.nevergrowold.holdhightheshop.BaseActivity.Companion.EXTRA_LISTING
import com.nevergrowold.holdhightheshop.BaseActivity.Companion.EXTRA_SELLER
import com.nevergrowold.holdhightheshop.BaseActivity.Companion.EXTRA_SELLER_UID
import com.nevergrowold.holdhightheshop.data.AppRepository
import com.nevergrowold.holdhightheshop.security.CampusEmailService
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/**
 * Regression coverage for GitHub issues #4 (chat animations), #5 (profile pictures),
 * #6 (sharing links), #7 (opening pictures in-app) and #8 (meetup locations).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OpenIssuesRegressionTest {

    private lateinit var app: Application
    private lateinit var peerSeller: Seller
    private lateinit var peerListing: Listing

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        Listings.reset()
        AppRepository.seedVerifiedTestSession(context = app)
        peerSeller = Seller(
            name = "Paolo Mendoza",
            initials = "PM",
            program = "CITCS",
            year = "3rd Year",
            rating = "4.9",
            onTime = "98%",
            completed = 4,
            lastMessage = "",
            online = true,
            uid = "uid_paolo",
            email = "paolo.mendoza@students.uc-bcf.edu.ph",
            avatarUri = "media://m_avatar_paolo",
        )
        AppRepository.registerTestStudent(peerSeller)
        peerListing = Listing(
            id = "lst_casio",
            title = "Casio fx-991EX",
            price = 850,
            program = "CITCS",
            condition = 0,
            type = 0,
            description = "Clean scientific calculator.",
            seller = peerSeller,
            meetup = "UC Library Lobby",
            photoUris = listOf("content://test/a.jpg", "content://test/b.jpg", "content://test/c.jpg"),
            ownerUid = peerSeller.uid,
        )
        AppRepository.addTestListing(peerListing)
    }

    @After
    fun tearDown() {
        CampusEmailService.testSender = null
        Listings.reset()
    }

    // #4: sending keeps the existing bubbles (and any spring still playing on them) instead of rebuilding the thread.
    @Test
    fun chatThread_sendingAppendsNewBubbleWithoutRebuildingExistingOnes() {
        val chat = Robolectric.buildActivity(
            ChatThreadActivity::class.java,
            Intent(app, ChatThreadActivity::class.java)
                .putExtra(EXTRA_SELLER, peerSeller.name)
                .putExtra(EXTRA_SELLER_UID, peerSeller.uid)
                .putExtra(EXTRA_LISTING, peerListing.id),
        ).setup().get()
        val list = chat.findViewById<LinearLayout>(R.id.messageList)
        val input = chat.findViewById<EditText>(R.id.inputMessage)

        input.setText("Is it still available?")
        chat.sendMessage(chat.findViewById(R.id.btnSend))
        ShadowLooper.idleMainLooper()
        assertEquals(1, list.childCount)
        val firstBubble = list.getChildAt(0)

        input.setText("I can meet at the library lobby.")
        chat.sendMessage(chat.findViewById(R.id.btnSend))
        ShadowLooper.idleMainLooper()

        assertEquals(2, list.childCount)
        assertSame(firstBubble, list.getChildAt(0))
        assertEquals(
            "I can meet at the library lobby.",
            list.getChildAt(1).findViewById<TextView>(R.id.bubbleText).text.toString(),
        )
    }

    // #5: other students' synced avatars are bound and clipped to the round badge.
    @Test
    fun sellerProfile_showsOtherStudentsAvatarClippedToCircle() {
        val profile = Robolectric.buildActivity(
            SellerProfileActivity::class.java,
            Intent(app, SellerProfileActivity::class.java)
                .putExtra(EXTRA_SELLER, peerSeller.name)
                .putExtra(EXTRA_SELLER_UID, peerSeller.uid),
        ).setup().get()

        val photo = profile.findViewById<AvatarImageView>(R.id.sellerAvatarPhoto)
        assertEquals(peerSeller.avatarUri, photo.tag)
        assertTrue(photo.clipToOutline)
        assertEquals("PM", profile.findViewById<TextView>(R.id.sellerInitials).text.toString())
    }

    // #6: shared links use the hosted share domain and resolve back to the same listing.
    @Test
    fun sharedListingLink_roundTripsToTheSameListing() {
        val url = AppIntents.listingUrl(peerListing.id)
        assertTrue(url.startsWith("https://${AppIntents.SHARE_HOST}/listing/"))
        assertEquals(
            AppIntents.DeepLinkRoute.ListingDetail(peerListing.id),
            AppIntents.parseDeepLink(Uri.parse(url)),
        )
        // Links shared by older builds still route into the app.
        assertEquals(
            AppIntents.DeepLinkRoute.ListingDetail(peerListing.id),
            AppIntents.parseDeepLink(Uri.parse("https://holdhightheshop.app/listing/${peerListing.id}")),
        )
    }

    // #7: photos open in the in-app viewer, never an external app chooser.
    @Test
    fun listingPhotos_openInAppViewerAtTappedPhoto() {
        val activityShadow = shadowOf(app)
        assertTrue(AppIntents.viewMediaRefs(app, peerListing.photoUris, startIndex = 1))
        val started = activityShadow.nextStartedActivity
        assertEquals(PhotoViewerActivity::class.java.name, started.component?.className)
        assertEquals(peerListing.photoUris, started.getStringArrayListExtra(PhotoViewerActivity.EXTRA_REFS))
        assertEquals(1, started.getIntExtra(PhotoViewerActivity.EXTRA_INDEX, -1))

        val viewer = Robolectric.buildActivity(PhotoViewerActivity::class.java, started).setup().get()
        assertEquals("2 / 3", viewer.findViewById<TextView>(R.id.viewerCounter).text.toString())
        assertEquals(View.VISIBLE, viewer.findViewById<View>(R.id.viewerImage).visibility)

        assertTrue(AppIntents.viewMediaRef(app, "content://test/chat.jpg"))
        assertEquals(PhotoViewerActivity::class.java.name, activityShadow.nextStartedActivity.component?.className)
    }

    // #8: Create listing (and every other meetup picker) offers the requested UC spots, each with a safety note.
    @Test
    fun meetupPoints_matchRequestedCampusSpotsWithLandmarkNotes() {
        assertEquals(
            listOf(
                "UC Gate 1 Security Desk",
                "UC Gate 2",
                "UC Gate 3",
                "UC Gate 5",
                "UC Main Library",
                "UC Media Library",
                "UC Canteen Area",
                "UC Legarda Campus",
                "UC Student Lounge",
                "UC Gymnasium",
            ),
            Listings.MEETUP_POINTS,
        )
        Listings.MEETUP_POINTS.forEach { spot ->
            assertTrue("missing landmark for $spot", !Listings.MEETUP_LANDMARKS[spot].isNullOrBlank())
        }
        // Listings saved with retired spots still get a note on the Safe Meetup sheet.
        assertTrue(!Listings.MEETUP_LANDMARKS["UC Library Lobby"].isNullOrBlank())
    }

    // Branded templates: Forgot password goes through the relay's server-minted reset link,
    // because Firebase refuses to let this project customise its own reset template.
    @Test
    fun forgotPassword_usesRelayPasswordResetAction_withOnlyTheRecipient() = runBlocking {
        val captured = mutableListOf<CampusEmailService.EmailPayload>()
        CampusEmailService.testSender = { payload ->
            captured += payload
            CampusEmailService.DeliveryResult.Sent
        }

        val result = AppRepository.sendPasswordReset(app, "  Juan.DelaCruz@Students.UC-BCF.edu.ph ")

        assertTrue(result.isSuccess)
        assertEquals(1, captured.size)
        val payload = captured.single()
        assertEquals(CampusEmailService.ACTION_PASSWORD_RESET, payload.action)
        assertEquals("juan.delacruz@students.uc-bcf.edu.ph", payload.to)
        // No link, code or template travels from the app: the relay mints and renders it.
        assertTrue(payload.fields.isEmpty())
        assertTrue(payload.template.isEmpty())
    }

    @Test
    fun forgotPassword_relayFailureStillReportsNeutralSuccess() = runBlocking {
        CampusEmailService.testSender = { CampusEmailService.DeliveryResult.Failed("Unsupported action") }
        assertTrue(AppRepository.sendPasswordReset(app, "juan.delacruz@students.uc-bcf.edu.ph").isSuccess)

        var calls = 0
        CampusEmailService.testSender = { calls++; CampusEmailService.DeliveryResult.Sent }
        assertTrue(AppRepository.sendPasswordReset(app, "someone@gmail.com").isFailure)
        assertEquals(0, calls)
    }
}
