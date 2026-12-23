package com.a1573595.musicplayer.ui.page.songlist

import android.Manifest.permission.POST_NOTIFICATIONS
import android.Manifest.permission.READ_EXTERNAL_STORAGE
import android.Manifest.permission.READ_MEDIA_AUDIO
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.a1573595.musicplayer.PlayerApplication
import com.a1573595.musicplayer.R
import com.a1573595.musicplayer.ui.MusicPlayerApp
import com.a1573595.musicplayer.ui.PermissionDialog
import com.a1573595.musicplayer.ui.halfOpenFold
import com.a1573595.musicplayer.ui.theme.MusicPlayerTheme

private const val ExitIntervalMillis = 2_000L

class SongListActivity : ComponentActivity() {
    private val player get() = (application as PlayerApplication).player

    private val audioPermission =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) READ_MEDIA_AUDIO else READ_EXTERNAL_STORAGE

    private val permissionRequest = registerForActivityResult(RequestMultiplePermissions()) { results ->
        // Nothing is in it when the request was interrupted, for example by a rotation.
        when (results[audioPermission]) {
            true -> {
                loadSongs()
                requestNotificationPermissionIfNeeded()
            }

            false -> isPermissionDialogShown = true
            null -> Unit
        }
    }

    private var isPermissionDialogShown by mutableStateOf(false)
    private var homeRequests by mutableIntStateOf(0)
    private var isNewlyOpened = false
    private var exitDeadline = 0L
    private var isMovedByKey = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isNewlyOpened = savedInstanceState == null

        enableEdgeToEdge()
        onBackPressedDispatcher.addCallback { exitOnSecondPress() }
        setContent {
            val inputModeManager = LocalInputModeManager.current
            val isInTouchMode = inputModeManager.inputMode == InputMode.Touch
            // The app does not see the key that ends touch mode, so this is true before it comes.
            LaunchedEffect(isInTouchMode) { isMovedByKey = isInTouchMode }
            Box(
                Modifier
                    .semantics { testTagsAsResourceId = true }
                    .onPreviewKeyEvent {
                        isMovedByKey = isInTouchMode || it.key == Key.Tab && it.type == KeyEventType.KeyDown
                        false
                    }
                    // Android gives the focus to the first thing that takes it: always before Android 9, and
                    // after key input since. That must not be the search field, which opens the keyboard.
                    .focusProperties { canFocus = inputModeManager.inputMode == InputMode.Touch || !isMovedByKey }
                    .focusTarget()
            ) {
                MusicPlayerApp(
                    player = player,
                    onOpenUrl = ::openInBrowser,
                    menuModifier = Modifier.semantics { testTagsAsResourceId = true },
                    fold = halfOpenFold(this@SongListActivity),
                    onStatusBarHidden = ::setStatusBarHidden,
                    homeRequests = homeRequests,
                    duringTransition = { BackHandler {} }
                )
            }
            if (isPermissionDialogShown) {
                MusicPlayerTheme {
                    PermissionDialog(
                        onAgree = {
                            isPermissionDialogShown = false
                            openAppSettings()
                        },
                        onDisagree = {
                            isPermissionDialogShown = false
                            finish()
                        },
                        onDismiss = { isPermissionDialogShown = false }
                    )
                }
            }
        }

        if (hasPermission(audioPermission)) {
            requestNotificationPermissionIfNeeded()
        } else {
            homeRequests++
            permissionRequest.launch(arrayOf(audioPermission))
        }
    }

    override fun onStart() {
        super.onStart()

        if (hasPermission(audioPermission)) loadSongs()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)

        homeRequests++
    }

    private fun loadSongs() {
        val state = player.state.value
        if (state.songs == null || (isNewlyOpened && !state.isPlaying)) player.reloadSongs()
        isNewlyOpened = false
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PERMISSION_GRANTED

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPermission(POST_NOTIFICATIONS)) {
            permissionRequest.launch(arrayOf(POST_NOTIFICATIONS))
        }
    }

    private fun setStatusBarHidden(isHidden: Boolean) {
        with(WindowCompat.getInsetsController(window, window.decorView)) {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isHidden) hide(WindowInsetsCompat.Type.statusBars()) else show(WindowInsetsCompat.Type.statusBars())
        }
    }

    private fun exitOnSecondPress() {
        val now = SystemClock.elapsedRealtime()
        if (now < exitDeadline) {
            finish()
        } else {
            showToast(R.string.press_again_to_exit)
            exitDeadline = now + ExitIntervalMillis
        }
    }

    private fun openInBrowser(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri())

        if (intent.resolveActivity(packageManager) != null) {
            startActivity(intent)
        } else {
            showToast(R.string.cant_open_browser)
        }
    }

    private fun openAppSettings() {
        startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null)
            )
        )
    }

    private fun showToast(message: Int) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
