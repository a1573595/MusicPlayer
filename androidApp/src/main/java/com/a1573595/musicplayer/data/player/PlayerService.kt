package com.a1573595.musicplayer.data.player

import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.a1573595.musicplayer.PlayerApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class PlayerService : Service() {
    companion object {
        const val CHANNEL_ID_MUSIC = "app.MUSIC"
        const val CHANNEL_NAME_MUSIC = "Music"
        const val NOTIFICATION_ID_MUSIC = 101

        const val BROADCAST_ID_MUSIC = 201
        const val NOTIFICATION_PREVIOUS = "notification.PREVIOUS"
        const val NOTIFICATION_PLAY = "notification.PLAY"
        const val NOTIFICATION_NEXT = "notification.NEXT"
        const val NOTIFICATION_CANCEL = "notification.CANCEL"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(p0: Context?, intent: Intent?) {
            when (intent?.action) {
                NOTIFICATION_PREVIOUS -> player.skipToPrevious()
                NOTIFICATION_PLAY -> player.togglePlay()
                NOTIFICATION_NEXT -> player.skipToNext()
                NOTIFICATION_CANCEL -> {
                    player.pause()
                    app.serviceWanted.value = false
                }
            }
        }
    }

    private val app get() = application as PlayerApplication
    private val player get() = app.player

    private lateinit var notificationFactory: PlaybackNotificationFactory
    private var watchJob: Job? = null

    override fun onCreate() {
        super.onCreate()

        notificationFactory = PlaybackNotificationFactory(this)
        notificationFactory.createNotificationChannel()
        registerReceiver()
    }

    override fun onBind(intent: Intent): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent) {
        super.onTaskRemoved(rootIntent)

        if (!player.state.value.isPlaying) {
            app.serviceWanted.value = false
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID_MUSIC,
            createNotification(),
            getMediaPlaybackForegroundServiceType()
        )

        watchJob?.cancel()
        watchJob = serviceScope.launch {
            val notificationJob = launch { updateNotification() }
            app.serviceWanted.first { !it }
            notificationJob.cancel()
            ServiceCompat.stopForeground(this@PlayerService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        unregisterReceiver(receiver)
        serviceScope.cancel()

        super.onDestroy()
    }

    private suspend fun updateNotification() {
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager

        player.state
            .map { it.currentSong to it.isPlaying }
            .distinctUntilChanged()
            .drop(1)
            .collect { notificationManager.notify(NOTIFICATION_ID_MUSIC, createNotification()) }
    }

    private fun createNotification() =
        player.state.value.let { notificationFactory.create(it.currentSong, it.isPlaying) }

    private fun getMediaPlaybackForegroundServiceType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
    }

    private fun registerReceiver() {
        val intentFilter = IntentFilter()
        intentFilter.addAction(NOTIFICATION_PREVIOUS)
        intentFilter.addAction(NOTIFICATION_PLAY)
        intentFilter.addAction(NOTIFICATION_NEXT)
        intentFilter.addAction(NOTIFICATION_CANCEL)

        ContextCompat.registerReceiver(
            this,
            receiver,
            intentFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }
}
