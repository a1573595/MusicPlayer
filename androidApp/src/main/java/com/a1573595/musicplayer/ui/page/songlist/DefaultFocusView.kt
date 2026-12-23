package com.a1573595.musicplayer.ui.page.songlist

import android.app.Activity
import android.content.Context
import android.graphics.Rect
import android.view.View
import android.view.ViewTreeObserver.OnTouchModeChangeListener
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Takes the focus that Android hands out when no control has it: always before Android 9, and outside touch mode since.
 * The search field would get it otherwise, and open the keyboard.
 *
 * Put it before the content, because Android tries the views in order.
 */
class DefaultFocusView(context: Context) : View(context) {
    // Android calls this before it hands out the focus. It drops the key that ended touch mode if a view takes it then.
    private val onTouchModeChange = OnTouchModeChangeListener { isInTouchMode ->
        if (!isInTouchMode && !rootView.hasFocus()) requestFocus()
    }

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        alpha = 0f
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnTouchModeChangeListener(onTouchModeChange)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnTouchModeChangeListener(onTouchModeChange)
        super.onDetachedFromWindow()
    }

    /** Android leaves the keyboard open when the activity is recreated in the same window. */
    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        if (!gainFocus) return

        val window = (context as Activity).window
        WindowCompat.getInsetsController(window, this).hide(WindowInsetsCompat.Type.ime())
    }

    /** Hides this view from Tab and the arrow keys. */
    override fun addFocusables(views: ArrayList<View>?, direction: Int, focusableMode: Int) = Unit

    /** Searches as if nothing had the focus: this view is inside the content, so its place gives no direction. */
    override fun focusSearch(direction: Int): View? = parent?.focusSearch(null, FOCUS_DOWN)
}
