package com.a1573595.musicplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.a1573595.musicplayer.PlayerApplication
import com.a1573595.musicplayer.R
import com.a1573595.musicplayer.common.format.toSystemText
import com.a1573595.musicplayer.data.player.PlayerService
import com.a1573595.musicplayer.data.player.openAppIntent
import com.a1573595.musicplayer.domain.player.PlaybackState
import com.a1573595.musicplayer.domain.player.WidgetCommand

class PlayerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        updateAll(context, (context.applicationContext as PlayerApplication).player.state.value)
    }

    companion object {
        fun updateAll(context: Context, state: PlaybackState) {
            // It is null on a device without widgets.
            val manager: AppWidgetManager? = AppWidgetManager.getInstance(context)
            manager?.updateAppWidget(ComponentName(context, PlayerWidget::class.java), createViews(context, state))
        }

        fun createViews(context: Context, state: PlaybackState): RemoteViews {
            val song = state.currentSong
            val title = when {
                song != null -> song.name.toSystemText()
                state.songs == null -> context.getString(R.string.widget_open_app)
                else -> context.getString(R.string.no_song_found)
            }
            val playCommand = if (state.isPlaying) WidgetCommand.Pause else WidgetCommand.Play

            return RemoteViews(context.packageName, R.layout.widget_stack).apply {
                setTextViewText(R.id.widget_title, title)
                setViewVisibility(R.id.widget_buttons, if (song == null) View.GONE else View.VISIBLE)
                setImageViewResource(
                    R.id.widget_play,
                    if (state.isPlaying) R.drawable.widget_pause else R.drawable.widget_play
                )
                // The launcher would read the layout's own texts in its language, not in the app's.
                setContentDescription(R.id.widget_previous, context.getString(R.string.previous))
                setContentDescription(
                    R.id.widget_play,
                    context.getString(if (state.isPlaying) R.string.pause else R.string.play)
                )
                setContentDescription(R.id.widget_next, context.getString(R.string.next))
                setOnClickPendingIntent(
                    R.id.widget_previous,
                    commandIntent(context, WidgetCommand.Previous, song?.id)
                )
                setOnClickPendingIntent(R.id.widget_play, commandIntent(context, playCommand, song?.id))
                setOnClickPendingIntent(R.id.widget_next, commandIntent(context, WidgetCommand.Next, song?.id))
                setOnClickPendingIntent(android.R.id.background, openAppIntent(context))
            }
        }

        private fun commandIntent(context: Context, command: WidgetCommand, shownSongId: String?): PendingIntent {
            val intent = Intent(context, PlayerService::class.java)
                .setAction(command.name)
                .putExtra(PlayerService.EXTRA_SHOWN_SONG_ID, shownSongId)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(context, 0, intent, flags)
            } else {
                PendingIntent.getService(context, 0, intent, flags)
            }
        }
    }
}
