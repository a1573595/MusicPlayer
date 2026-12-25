package com.a1573595.musicplayer

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.test.platform.app.InstrumentationRegistry

const val E2E_WAIT_TIMEOUT_MILLIS = 10_000L
const val E2E_TEST_TIMEOUT_MILLIS = 30_000L

private const val E2E_POLL_INTERVAL_MILLIS = 50L

fun waitUntil(
    description: String,
    timeoutMillis: Long = E2E_WAIT_TIMEOUT_MILLIS,
    condition: () -> Boolean
) {
    val deadline = SystemClock.elapsedRealtime() + timeoutMillis

    do {
        if (condition()) return
        SystemClock.sleep(E2E_POLL_INTERVAL_MILLIS)
    } while (SystemClock.elapsedRealtime() < deadline)

    throw AssertionError("Timed out waiting for $description")
}

/** Throws what [action] throws. On the main thread itself that would end the whole run. */
fun <T> onMain(action: () -> T): T {
    var result: Result<T>? = null
    InstrumentationRegistry.getInstrumentation().runOnMainSync { result = runCatching(action) }
    return checkNotNull(result).getOrThrow()
}

fun <T : Activity> Instrumentation.waitForActivity(activityClass: Class<T>, trigger: () -> Unit): T {
    val monitor = addMonitor(activityClass.name, null, false)

    try {
        trigger()

        val activity = waitForMonitorWithTimeout(monitor, E2E_WAIT_TIMEOUT_MILLIS)
            ?: throw AssertionError("Timed out waiting for ${activityClass.simpleName}")

        return checkNotNull(activityClass.cast(activity))
    } finally {
        removeMonitor(monitor)
    }
}

/** Returns after `onStart`, where the app begins to read the songs. The monitor alone returns before it. */
fun <T : ComponentActivity> Instrumentation.launchActivity(activityClass: Class<T>): T =
    waitForActivity(activityClass) {
        targetContext.startActivity(
            Intent(targetContext, activityClass).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.also { activity ->
        waitUntil("${activityClass.simpleName} to start") {
            activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
    }
