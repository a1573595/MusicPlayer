package com.a1573595.musicplayer.ui.page.songlist

import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.a1573595.musicplayer.E2E_TEST_TIMEOUT_MILLIS
import com.a1573595.musicplayer.grantE2EPermissions
import com.a1573595.musicplayer.launchActivity
import com.a1573595.musicplayer.waitUntil
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Real touches in real time, because the menu is a window of its own that takes a moment to appear. */
@RunWith(AndroidJUnit4::class)
class InfoMenuTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var activity: SongListActivity

    @Before
    fun setUp() {
        instrumentation.grantE2EPermissions()
        activity = instrumentation.launchActivity(SongListActivity::class.java)
    }

    @After
    fun tearDown() = instrumentation.runOnMainSync { activity.finish() }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun secondTapOnTheButton_whileTheMenuAppears_closesIt() {
        var button: Rect? = null
        waitUntil("the info button") {
            button = instrumentation.uiAutomation.rootInActiveWindow?.find("song_search_bar_info")
            button != null
        }

        for (millisAfterTheMenuAppears in 0L..60L step 4) {
            tap(button!!)
            val deadline = SystemClock.uptimeMillis() + 2_000
            while (!isMenuOpen() && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(1)
            assertTrue("the first tap opens the menu", isMenuOpen())
            SystemClock.sleep(millisAfterTheMenuAppears)
            tap(button!!)

            // Long enough for a menu that opens again to be there.
            SystemClock.sleep(500)
            waitUntil("the menu to close, tapped $millisAfterTheMenuAppears ms after it appeared") {
                !isMenuOpen() && activity.hasWindowFocus()
            }
        }
    }

    private fun tap(target: Rect) {
        val downTime = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, downTime, target)
        SystemClock.sleep(80)
        touch(MotionEvent.ACTION_UP, downTime, target)
    }

    private fun touch(action: Int, downTime: Long, target: Rect) {
        val event = MotionEvent.obtain(
            downTime, SystemClock.uptimeMillis(), action, target.exactCenterX(), target.exactCenterY(), 0
        )
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        instrumentation.uiAutomation.injectInputEvent(event, true)
        event.recycle()
    }

    /** WindowInspector needs Android 10. Toasts of earlier tests are windows of the app too before Android 11. */
    private fun isMenuOpen(): Boolean {
        val windowManager = Class.forName("android.view.WindowManagerGlobal")
        val windows = windowManager.getMethod("getViewRootNames")
            .invoke(windowManager.getMethod("getInstance").invoke(null)) as Array<*>
        return windows.count { !"$it".startsWith("Toast/") } > 1
    }

    private fun AccessibilityNodeInfo.find(identifier: String): Rect? {
        if (viewIdResourceName == identifier) return Rect().also(::getBoundsInScreen)
        return (0 until childCount).firstNotNullOfOrNull { getChild(it)?.find(identifier) }
    }
}
