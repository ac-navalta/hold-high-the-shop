package com.nevergrowold.holdhightheshop

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import androidx.appcompat.widget.AppCompatImageView
import kotlin.math.abs

/**
 * Full-screen photo surface for [PhotoViewerActivity].
 *
 * - Pinch to zoom (1x..4x) and drag to pan while zoomed, always clamped to the photo edges.
 * - Double-tap toggles between fit and 2.5x around the tapped point.
 * - At 1x, a horizontal swipe asks the host to page ([onSwipe]) and a vertical drag
 *   pulls the photo away to dismiss ([onDismissDrag] / [onDismiss]).
 */
class ZoomableImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AppCompatImageView(context, attrs, defStyleAttr) {

    /** Single tap (toggles the viewer chrome). */
    var onSingleTap: (() -> Unit)? = null

    /** Horizontal swipe at 1x: `+1` = next photo, `-1` = previous photo. Return false if there is none. */
    var onSwipe: ((direction: Int) -> Boolean)? = null

    /** Vertical drag progress at 1x, 0..1, so the host can fade the backdrop. */
    var onDismissDrag: ((progress: Float) -> Unit)? = null

    /** Vertical drag released past the threshold. */
    var onDismiss: (() -> Unit)? = null

    private val baseMatrix = Matrix()
    private val userMatrix = Matrix()
    private val drawMatrix = Matrix()
    private val values = FloatArray(9)
    private val tmpRect = RectF()

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val density = resources.displayMetrics.density
    private val flingVelocity = 900f * density

    private var zoomAnimator: ValueAnimator? = null
    private var scaling = false

    // 1x drag state (paging / dismiss)
    private var downX = 0f
    private var downY = 0f
    private var dragMode = DRAG_NONE
    private var velocityTracker: VelocityTracker? = null

    val currentScale: Float
        get() {
            userMatrix.getValues(values)
            return values[Matrix.MSCALE_X]
        }

    private val isZoomed: Boolean get() = currentScale > 1.01f

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                zoomAnimator?.cancel()
                scaling = true
                resetDrag()
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val current = currentScale
                val target = (current * detector.scaleFactor).coerceIn(MIN_SCALE * 0.85f, MAX_SCALE * 1.15f)
                val factor = target / current
                userMatrix.postScale(factor, factor, detector.focusX, detector.focusY)
                applyMatrix(clamp = true)
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                val current = currentScale
                when {
                    current < MIN_SCALE -> animateZoomTo(MIN_SCALE, width / 2f, height / 2f)
                    current > MAX_SCALE -> animateZoomTo(MAX_SCALE, detector.focusX, detector.focusY)
                }
            }
        },
    )

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                onSingleTap?.invoke()
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (isZoomed) {
                    animateZoomTo(MIN_SCALE, width / 2f, height / 2f)
                } else {
                    animateZoomTo(DOUBLE_TAP_SCALE, e.x, e.y)
                }
                return true
            }

            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
                if (scaling || !isZoomed) return false
                userMatrix.postTranslate(-distanceX, -distanceY)
                applyMatrix(clamp = true)
                return true
            }
        },
    )

    init {
        scaleType = ScaleType.MATRIX
        isClickable = true
    }

    override fun setImageDrawable(drawable: Drawable?) {
        super.setImageDrawable(drawable)
        resetZoom()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        resetZoom()
    }

    fun resetZoom() {
        zoomAnimator?.cancel()
        userMatrix.reset()
        updateBaseMatrix()
        applyMatrix(clamp = false)
    }

    private fun updateBaseMatrix() {
        val d = drawable ?: return
        val viewW = width.toFloat()
        val viewH = height.toFloat()
        if (viewW <= 0f || viewH <= 0f || d.intrinsicWidth <= 0 || d.intrinsicHeight <= 0) return
        baseMatrix.setRectToRect(
            RectF(0f, 0f, d.intrinsicWidth.toFloat(), d.intrinsicHeight.toFloat()),
            RectF(0f, 0f, viewW, viewH),
            Matrix.ScaleToFit.CENTER,
        )
    }

    private fun applyMatrix(clamp: Boolean) {
        if (clamp) clampTranslation()
        drawMatrix.set(baseMatrix)
        drawMatrix.postConcat(userMatrix)
        imageMatrix = drawMatrix
    }

    /** Keeps the zoomed photo covering the viewport (or centred when smaller than it). */
    private fun clampTranslation() {
        val d = drawable ?: return
        drawMatrix.set(baseMatrix)
        drawMatrix.postConcat(userMatrix)
        tmpRect.set(0f, 0f, d.intrinsicWidth.toFloat(), d.intrinsicHeight.toFloat())
        drawMatrix.mapRect(tmpRect)
        val viewW = width.toFloat()
        val viewH = height.toFloat()
        val dx = when {
            tmpRect.width() <= viewW -> (viewW - tmpRect.width()) / 2f - tmpRect.left
            tmpRect.left > 0f -> -tmpRect.left
            tmpRect.right < viewW -> viewW - tmpRect.right
            else -> 0f
        }
        val dy = when {
            tmpRect.height() <= viewH -> (viewH - tmpRect.height()) / 2f - tmpRect.top
            tmpRect.top > 0f -> -tmpRect.top
            tmpRect.bottom < viewH -> viewH - tmpRect.bottom
            else -> 0f
        }
        userMatrix.postTranslate(dx, dy)
    }

    private fun animateZoomTo(targetScale: Float, focusX: Float, focusY: Float) {
        zoomAnimator?.cancel()
        val start = currentScale
        if (!Motion.enabled(context)) {
            userMatrix.postScale(targetScale / start, targetScale / start, focusX, focusY)
            applyMatrix(clamp = true)
            return
        }
        var last = start
        zoomAnimator = ValueAnimator.ofFloat(start, targetScale).apply {
            duration = 240L
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { anim ->
                val next = anim.animatedValue as Float
                val factor = next / last
                last = next
                userMatrix.postScale(factor, factor, focusX, focusY)
                applyMatrix(clamp = true)
            }
            start()
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)
        if (event.pointerCount > 1 || scaleDetector.isInProgress) {
            parent?.requestDisallowInterceptTouchEvent(true)
        }
        handleUnzoomedDrag(event)
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            scaling = false
        }
        return true
    }

    private fun handleUnzoomedDrag(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                dragMode = DRAG_NONE
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain().apply { addMovement(event) }
            }
            MotionEvent.ACTION_MOVE -> {
                velocityTracker?.addMovement(event)
                if (scaling || isZoomed || event.pointerCount > 1) {
                    if (dragMode != DRAG_NONE) settleDrag()
                    return
                }
                val dx = event.rawX - downX
                val dy = event.rawY - downY
                if (dragMode == DRAG_NONE) {
                    dragMode = when {
                        abs(dx) > touchSlop && abs(dx) > abs(dy) -> DRAG_PAGE
                        abs(dy) > touchSlop && abs(dy) > abs(dx) -> DRAG_DISMISS
                        else -> DRAG_NONE
                    }
                }
                when (dragMode) {
                    DRAG_PAGE -> translationX = dx * 0.6f
                    DRAG_DISMISS -> {
                        translationY = dy
                        val progress = (abs(dy) / (height * 0.5f).coerceAtLeast(1f)).coerceIn(0f, 1f)
                        scaleX = 1f - 0.12f * progress
                        scaleY = 1f - 0.12f * progress
                        onDismissDrag?.invoke(progress)
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                velocityTracker?.addMovement(event)
                velocityTracker?.computeCurrentVelocity(1000)
                val vx = velocityTracker?.xVelocity ?: 0f
                val vy = velocityTracker?.yVelocity ?: 0f
                val dx = event.rawX - downX
                val dy = event.rawY - downY
                when (dragMode) {
                    DRAG_PAGE -> {
                        val dir = if (dx < 0) 1 else -1
                        val passed = abs(dx) > width * 0.18f || (abs(vx) > flingVelocity && vx * dx > 0)
                        if (passed && onSwipe?.invoke(dir) == true) {
                            translationX = 0f
                        } else {
                            settleDrag()
                        }
                    }
                    DRAG_DISMISS -> {
                        val passed = abs(dy) > height * 0.18f || (abs(vy) > flingVelocity && vy * dy > 0)
                        if (passed) onDismiss?.invoke() else settleDrag()
                    }
                }
                resetDrag()
            }
            MotionEvent.ACTION_CANCEL -> {
                if (dragMode != DRAG_NONE) settleDrag()
                resetDrag()
            }
        }
    }

    private fun settleDrag() {
        dragMode = DRAG_NONE
        onDismissDrag?.invoke(0f)
        animate().translationX(0f).translationY(0f).scaleX(1f).scaleY(1f)
            .setDuration(if (Motion.enabled(context)) 220L else 0L)
            .setInterpolator(DecelerateInterpolator(1.4f))
            .start()
    }

    private fun resetDrag() {
        dragMode = DRAG_NONE
        velocityTracker?.recycle()
        velocityTracker = null
    }

    override fun onDetachedFromWindow() {
        zoomAnimator?.cancel()
        velocityTracker?.recycle()
        velocityTracker = null
        super.onDetachedFromWindow()
    }

    private companion object {
        const val MIN_SCALE = 1f
        const val MAX_SCALE = 4f
        const val DOUBLE_TAP_SCALE = 2.5f
        const val DRAG_NONE = 0
        const val DRAG_PAGE = 1
        const val DRAG_DISMISS = 2
    }
}
