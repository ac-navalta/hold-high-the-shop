package com.nevergrowold.holdhightheshop

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.nevergrowold.holdhightheshop.media.ImagePipeline
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * In-app full-screen photo viewer for listing photos, chat photos and listing drafts.
 *
 * Replaces the old `ACTION_VIEW` hand-off (which asked the student to pick an external
 * gallery app). Photos stay inside the app: pinch / double-tap to zoom, swipe sideways
 * between a listing's photos, swipe down or tap close to dismiss.
 */
class PhotoViewerActivity : BaseActivity() {

    private lateinit var root: View
    private lateinit var image: ZoomableImageView
    private lateinit var progress: View
    private lateinit var error: View
    private lateinit var chrome: View
    private lateinit var counter: TextView

    private var refs: List<String> = emptyList()
    private var index = 0
    private var loadJob: Job? = null
    private var chromeVisible = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContentView(R.layout.activity_photo_viewer)

        refs = intent.getStringArrayListExtra(EXTRA_REFS).orEmpty().filter { it.isNotBlank() }
        if (refs.isEmpty()) {
            finish()
            return
        }
        index = (savedInstanceState?.getInt(STATE_INDEX) ?: intent.getIntExtra(EXTRA_INDEX, 0))
            .coerceIn(0, refs.lastIndex)

        root = findViewById(R.id.viewerRoot)
        image = findViewById(R.id.viewerImage)
        progress = findViewById(R.id.viewerProgress)
        error = findViewById(R.id.viewerError)
        chrome = findViewById(R.id.viewerChrome)
        counter = findViewById(R.id.viewerCounter)

        val chromeTop = chrome.paddingTop
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            chrome.updatePadding(top = chromeTop + bars.top)
            insets
        }

        findViewById<View>(R.id.viewerClose).setOnClickListener { close() }
        image.onSingleTap = { setChromeVisible(!chromeVisible) }
        image.onSwipe = { dir -> page(dir) }
        image.onDismissDrag = { p ->
            root.setBackgroundColor(Color.argb((255 * (1f - p * 0.85f)).toInt(), 0, 0, 0))
            chrome.alpha = if (chromeVisible) 1f - p else 0f
        }
        image.onDismiss = { close() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = close()
        })

        showPhoto(animateFrom = 0)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_INDEX, index)
    }

    private fun page(direction: Int): Boolean {
        val next = index + direction
        if (next !in refs.indices) return false
        index = next
        showPhoto(animateFrom = direction)
        return true
    }

    /** @param animateFrom `+1` slides the new photo in from the right, `-1` from the left, `0` no slide. */
    private fun showPhoto(animateFrom: Int) {
        val ref = refs[index]
        counter.isVisible = refs.size > 1
        counter.text = getString(R.string.photo_count_format, index + 1, refs.size)
        error.isVisible = false

        val preview = ImagePipeline.cachedPreview(ref)
        if (preview != null) image.setImageBitmap(preview) else image.setImageDrawable(null)
        progress.isVisible = preview == null

        if (animateFrom != 0 && Motion.enabled(this)) {
            image.translationX = animateFrom * image.width * 0.35f
            image.alpha = 0.4f
            image.animate().translationX(0f).alpha(1f)
                .setDuration(220L)
                .setInterpolator(DecelerateInterpolator(1.6f))
                .start()
        }

        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            val full = ImagePipeline.loadFullBitmap(this@PhotoViewerActivity, ref)
            if (refs.getOrNull(index) != ref) return@launch
            progress.isVisible = false
            if (full != null) {
                image.setImageBitmap(full)
            } else if (preview == null) {
                error.isVisible = true
            }
        }
    }

    private fun setChromeVisible(visible: Boolean) {
        chromeVisible = visible
        chrome.animate().alpha(if (visible) 1f else 0f)
            .setDuration(if (Motion.enabled(this)) 160L else 0L)
            .withStartAction { if (visible) chrome.isVisible = true }
            .withEndAction { if (!visible) chrome.isVisible = false }
            .start()
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (visible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun close() {
        finish()
    }

    companion object {
        const val EXTRA_REFS = "photo_refs"
        const val EXTRA_INDEX = "photo_index"
        private const val STATE_INDEX = "state_photo_index"

        fun intent(context: Context, refs: List<String>, startIndex: Int = 0): Intent =
            Intent(context, PhotoViewerActivity::class.java)
                .putStringArrayListExtra(EXTRA_REFS, ArrayList(refs))
                .putExtra(EXTRA_INDEX, startIndex.coerceAtLeast(0))

        /** Opens [refs] full-screen inside the app, starting at [startIndex]. */
        fun open(context: Context, refs: List<String>, startIndex: Int = 0): Boolean {
            if (refs.none { it.isNotBlank() }) return false
            val launch = intent(context, refs, startIndex)
            if (context !is android.app.Activity) launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            return true
        }
    }
}
