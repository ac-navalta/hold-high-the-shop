package com.nevergrowold.holdhightheshop

import android.app.Application
import android.content.Intent
import android.view.LayoutInflater
import android.widget.ScrollView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.test.core.app.ApplicationProvider
import com.nevergrowold.holdhightheshop.data.AppRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

/** Pull-to-refresh on the main lists (requested after submission). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PullToRefreshTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        Listings.reset()
        AppRepository.seedVerifiedTestSession(context = app)
    }

    @After
    fun tearDown() {
        Listings.reset()
    }

    @Test
    fun everyMainListIsWrappedInPullToRefresh() {
        val screens = listOf(
            R.layout.tab_home,
            R.layout.tab_market,
            R.layout.tab_chats,
            R.layout.tab_profile,
            R.layout.activity_saved,
            R.layout.activity_notifications,
        )
        val themed = android.view.ContextThemeWrapper(app, R.style.Theme_HoldHighTheShop)
        screens.forEach { layout ->
            val root = LayoutInflater.from(themed).inflate(layout, null)
            val swipe = root.findViewById<SwipeRefreshLayout>(R.id.pullToRefresh)
            assertNotNull("missing pullToRefresh in ${app.resources.getResourceEntryName(layout)}", swipe)
            assertTrue(
                "pullToRefresh must wrap the screen's ScrollView in ${app.resources.getResourceEntryName(layout)}",
                swipe.getChildAt(swipe.childCount - 1) is ScrollView,
            )
        }
    }

    @Test
    fun pullingDownRefreshesAndStopsTheSpinner() {
        val saved = Robolectric.buildActivity(SavedActivity::class.java, Intent(app, SavedActivity::class.java))
            .setup().get()
        val swipe = saved.findViewById<SwipeRefreshLayout>(R.id.pullToRefresh)

        swipe.isRefreshing = true
        refreshListenerOf(swipe).onRefresh()
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)

        assertFalse("spinner must stop once the refresh finishes", swipe.isRefreshing)
    }

    @Test
    fun refreshWithoutFirebaseStaysLocalAndBumpsState() = runBlocking {
        val before = AppRepository.stateVersion.value
        assertEquals(AppRepository.RefreshResult.LOCAL_ONLY, AppRepository.refreshFromServer(app))
        assertTrue(AppRepository.stateVersion.value > before)
    }

    private fun refreshListenerOf(swipe: SwipeRefreshLayout): SwipeRefreshLayout.OnRefreshListener {
        val field = SwipeRefreshLayout::class.java.getDeclaredField("mListener")
        field.isAccessible = true
        return field.get(swipe) as SwipeRefreshLayout.OnRefreshListener
    }
}
