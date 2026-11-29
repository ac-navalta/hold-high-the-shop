package com.nevergrowold.holdhightheshop

import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.nevergrowold.holdhightheshop.data.AppRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Pull-to-refresh for the main lists (Home, Market, Chats, Profile, Saved, Notifications).
 *
 * Pulling down asks [AppRepository.refreshFromServer] to re-subscribe the live Firestore
 * listeners. Screens already re-render whenever [AppRepository.stateVersion] changes, so
 * [onRefreshed] is only needed by screens that don't observe it.
 */
object PullToRefresh {

    /** Keeps the spinner up long enough to read as "it did something" on fast networks. */
    private const val MIN_SPINNER_MS = 500L

    fun install(
        layout: SwipeRefreshLayout?,
        activity: ComponentActivity,
        onRefreshed: (() -> Unit)? = null,
    ) {
        layout ?: return
        layout.setColorSchemeResources(R.color.uc_green)
        layout.setProgressBackgroundColorSchemeResource(R.color.white)
        layout.setOnRefreshListener {
            activity.lifecycleScope.launch {
                val startedAt = SystemClock.elapsedRealtime()
                val result = runCatching { AppRepository.refreshFromServer(activity) }
                    .getOrDefault(AppRepository.RefreshResult.REFRESHED)
                onRefreshed?.invoke()
                val elapsed = SystemClock.elapsedRealtime() - startedAt
                if (elapsed < MIN_SPINNER_MS) delay(MIN_SPINNER_MS - elapsed)
                layout.isRefreshing = false
                if (result == AppRepository.RefreshResult.OFFLINE) {
                    Toast.makeText(activity, R.string.toast_refresh_offline, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    /** For screens whose list starts under a transparent status bar (Home): drop the spinner below it. */
    fun offsetForTopInset(layout: SwipeRefreshLayout?, topInsetPx: Int) {
        layout ?: return
        val density = layout.resources.displayMetrics.density
        val start = topInsetPx - (40 * density).toInt()
        val end = topInsetPx + (64 * density).toInt()
        layout.setProgressViewOffset(false, start, end)
    }
}
