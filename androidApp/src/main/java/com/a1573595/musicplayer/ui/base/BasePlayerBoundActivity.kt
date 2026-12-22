package com.a1573595.musicplayer.ui.base

import android.Manifest.permission.READ_EXTERNAL_STORAGE
import android.Manifest.permission.READ_MEDIA_AUDIO
import android.Manifest.permission.POST_NOTIFICATIONS
import android.content.*
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.lifecycle.lifecycleScope
import com.a1573595.musicplayer.BuildConfig
import com.a1573595.musicplayer.PlayerApplication
import com.a1573595.musicplayer.R
import com.a1573595.musicplayer.domain.player.PlaybackCoordinator
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

abstract class BasePlayerBoundActivity<P : BasePresenter<*>> : BaseActivity<P>() {
    companion object {
        const val EXTRA_SKIP_PLAYER_BINDING_FOR_TESTS =
            "com.a1573595.musicplayer.extra.SKIP_PLAYER_BINDING_FOR_TESTS"
    }

    private val requestWriteExternalStorage: Int = 10
    private val requestReadMediaAudio: Int = 11
    private val requestPostNotifications: Int = 12

    private var isConnected: Boolean = false
    private var stateJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        checkPermission()
    }

    override fun onStart() {
        super.onStart()

        if (hasAudioPermission()) {
            connectPlayer()
        }
    }

    override fun onStop() {
        super.onStop()

        stateJob?.cancel()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (grantResults.isEmpty()) return
        when (requestCode) {
            requestWriteExternalStorage, requestReadMediaAudio -> if (grantResults[0] == PERMISSION_GRANTED) {
                connectPlayer()
                requestNotificationPermissionIfNeeded()
            } else {
                showNeedPermissionDialog()
            }

            requestPostNotifications -> Unit
        }
    }

    private fun checkPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!hasPermission(READ_MEDIA_AUDIO)) {
                requestPermission(requestReadMediaAudio, READ_MEDIA_AUDIO)
            } else {
                requestNotificationPermissionIfNeeded()
            }
        } else if (!hasPermission(READ_EXTERNAL_STORAGE)) {
            requestPermission(requestWriteExternalStorage, READ_EXTERNAL_STORAGE)
        }
    }

    private fun hasAudioPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(READ_MEDIA_AUDIO)
        } else {
            hasPermission(READ_EXTERNAL_STORAGE)
        }
    }

    private fun connectPlayer() {
        if (!shouldConnectPlayer()) return

        val player = (application as PlayerApplication).player
        if (!isConnected) {
            isConnected = true
            playerConnected(player)
        }

        stateJob?.cancel()
        stateJob = lifecycleScope.launch {
            player.state.collect { updateState() }
        }
    }

    private fun shouldConnectPlayer(): Boolean {
        return !BuildConfig.DEBUG ||
            !intent.getBooleanExtra(EXTRA_SKIP_PLAYER_BINDING_FOR_TESTS, false)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasPermission(POST_NOTIFICATIONS)
        ) {
            requestPermission(requestPostNotifications, POST_NOTIFICATIONS)
        }
    }

    private fun showNeedPermissionDialog() {
        MaterialAlertDialogBuilder(this, R.style.AnimationDialog)
            .setTitle(getString(R.string.permission_requirement))
            .setMessage(getString(R.string.need_permission_to_access))
            .setPositiveButton(getString(R.string.agree)) { dialog, _ ->
                dialog.dismiss()
                openAPPSettings()
            }
            .setNegativeButton(getString(R.string.disagree)) { dialog, _ ->
                dialog.dismiss()
                finish()
            }
            .show()
    }

    private fun openAPPSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)
        )
        startActivity(intent)
    }

    abstract fun playerConnected(player: PlaybackCoordinator)

    abstract fun updateState()
}
