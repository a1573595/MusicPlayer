package com.a1573595.musicplayer.ui.page.songlist

import android.app.Activity
import android.content.Context
import android.graphics.Rect
import android.view.View
import android.view.ViewTreeObserver.OnTouchModeChangeListener
import android.view.inputmethod.InputMethodManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat.OnControllableInsetsChangedListener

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

    // Android 13 forgets no request to show the keyboard that was made in split screen, and obeys it after the split.
    // It does so right after this call, so the answer has to wait.
    private val onControllableInsetsChange = OnControllableInsetsChangedListener { _, types ->
        if (types and WindowInsetsCompat.Type.ime() != 0) post {
            if (isFocused || !rootView.hasFocus()) {
                context.getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(windowToken, 0)
            }
        }
    }
    private val insetsController by lazy { WindowCompat.getInsetsController((context as Activity).window, this) }

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        alpha = 0f
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnTouchModeChangeListener(onTouchModeChange)
        insetsController.addOnControllableInsetsChangedListener(onControllableInsetsChange)
    }

    override fun onDetachedFromWindow() {
        insetsController.removeOnControllableInsetsChangedListener(onControllableInsetsChange)
        viewTreeObserver.removeOnTouchModeChangeListener(onTouchModeChange)
        super.onDetachedFromWindow()
    }

    /** Android leaves the keyboard open when the activity is recreated in the same window. */
    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        if (gainFocus) insetsController.hide(WindowInsetsCompat.Type.ime())
    }

    /** Hides this view from Tab and the arrow keys. */
    override fun addFocusables(views: ArrayList<View>?, direction: Int, focusableMode: Int) = Unit

    /** Searches as if nothing had the focus: this view is inside the content, so its place gives no direction. */
    override fun focusSearch(direction: Int): View? = parent?.focusSearch(null, FOCUS_DOWN)
}
