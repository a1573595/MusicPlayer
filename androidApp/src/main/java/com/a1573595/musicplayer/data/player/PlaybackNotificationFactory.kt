package com.a1573595.musicplayer.data.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.a1573595.musicplayer.R
import com.a1573595.musicplayer.common.format.toSystemText
import com.a1573595.musicplayer.domain.song.Song
import com.a1573595.musicplayer.ui.page.songlist.SongListActivity

class PlaybackNotificationFactory(
    private val context: Context
) {
    fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return
        }

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            PlayerService.CHANNEL_ID_MUSIC,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        )
        channel.description = context.getString(R.string.notification_channel_description)
        notificationManager.createNotificationChannel(channel)
    }

    fun create(song: Song?, isPlaying: Boolean): Notification {
        val name = song?.name?.toSystemText()
        val smallRemoteView = RemoteViews(context.packageName, R.layout.notification_small).apply {
            setTextViewText(R.id.tv_name, name)
        }
        val largeRemoteView = RemoteViews(context.packageName, R.layout.notification_large).apply {
            setTextViewText(R.id.tv_name, name)
            setImageViewResource(
                R.id.img_play,
                if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
            )
            // The system would read the layout's own texts in its language, not in the app's.
            setContentDescription(R.id.img_previous, context.getString(R.string.previous))
            setContentDescription(
                R.id.img_play,
                context.getString(if (isPlaying) R.string.pause else R.string.play)
            )
            setContentDescription(R.id.img_next, context.getString(R.string.next))
            setContentDescription(R.id.img_cancel, context.getString(R.string.close_player))
            setOnClickPendingIntent(R.id.img_previous, controlIntent(PlayerService.NOTIFICATION_PREVIOUS))
            setOnClickPendingIntent(R.id.img_play, controlIntent(PlayerService.NOTIFICATION_PLAY))
            setOnClickPendingIntent(R.id.img_next, controlIntent(PlayerService.NOTIFICATION_NEXT))
            setOnClickPendingIntent(R.id.img_cancel, controlIntent(PlayerService.NOTIFICATION_CANCEL))
        }

        return NotificationCompat.Builder(context, PlayerService.CHANNEL_ID_MUSIC)
            .setSmallIcon(R.drawable.ic_music)
            .setContentTitle(name)
            .setContentText(song?.author?.toSystemText())
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent(context))
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(smallRemoteView)
            .setCustomBigContentView(largeRemoteView)
            .build()
    }

    private fun controlIntent(action: String): PendingIntent {
        return PendingIntent.getBroadcast(
            context,
            PlayerService.BROADCAST_ID_MUSIC,
            Intent(action).setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/** Opens the app the way its launcher icon does. */
fun openAppIntent(context: Context): PendingIntent {
    val intent = Intent(context, SongListActivity::class.java)
    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
    intent.action = Intent.ACTION_MAIN
    intent.addCategory(Intent.CATEGORY_LAUNCHER)

    return PendingIntent.getActivity(
        context,
        System.currentTimeMillis().toInt(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}
