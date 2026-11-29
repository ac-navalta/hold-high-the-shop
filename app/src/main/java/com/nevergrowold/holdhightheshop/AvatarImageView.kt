package com.nevergrowold.holdhightheshop

import android.content.Context
import android.graphics.Outline
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.widget.AppCompatImageView
import com.nevergrowold.holdhightheshop.media.ImagePipeline

/**
 * Circular profile photo. Clips its content to an oval outline so a square
 * (centerCrop) bitmap never spills outside the round avatar badge.
 */
class AvatarImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AppCompatImageView(context, attrs, defStyleAttr) {

    init {
        scaleType = ScaleType.CENTER_CROP
        outlineProvider = OvalOutline
        clipToOutline = true
    }

    private object OvalOutline : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setOval(0, 0, view.width, view.height)
        }
    }
}

/** Binds a user's initials badge plus (when set) their synced profile photo on top of it. */
object Avatars {

    fun bind(initials: TextView?, photo: ImageView?, seller: Seller?) {
        bind(initials, photo, seller?.initials, seller?.avatarUri)
    }

    fun bind(initials: TextView?, photo: ImageView?, initialsText: String?, avatarRef: String?) {
        if (initialsText != null) initials?.text = initialsText
        if (photo == null) {
            initials?.visibility = View.VISIBLE
            return
        }
        ImagePipeline.bindAsync(photo, initials, avatarRef?.takeIf { it.isNotBlank() })
    }
}
