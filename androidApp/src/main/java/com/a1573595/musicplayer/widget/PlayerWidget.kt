package com.a1573595.musicplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import com.a1573595.musicplayer.PlayerApplication
import com.a1573595.musicplayer.R
import com.a1573595.musicplayer.common.format.toSystemText
import com.a1573595.musicplayer.data.player.PlayerService
import com.a1573595.musicplayer.data.player.openAppIntent
import com.a1573595.musicplayer.domain.player.PlaybackCoordinator
import com.a1573595.musicplayer.domain.player.PlaybackState
import com.a1573595.musicplayer.domain.player.WidgetCommand
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

private const val RowMinHeight = 50f
private const val WideMinHeight = 140f

/** The padding and the buttons, which leave the rest of the height to the title. */
private const val StackChrome = 64f
private const val WideChrome = 80f

/** Heights in font sizes, for Chinese, whose lines are taller. The space below a single line may be cut. */
private const val OneLine = 1.3f
private const val TwoLines = 2 * 1.45f

/** Larger text leaves no room for the title beside or above the buttons. */
private const val MaxFontScale = 1.3f

/** Android stops the app when a broadcast in the background, such as a widget update, takes 60 seconds. */
private const val MaxReadingMillis = 8_000L

class PlayerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        val app = context.applicationContext as PlayerApplication
        val canReadSongs = app.canReadSongs()
        updateAll(app, if (canReadSongs) app.player.state.value else PlaybackState())

        if (canReadSongs && app.player.state.value.songs == null) keepProcessWhileReading(app.player)
    }

    /** The app draws the widget when the songs are there. Without this Android may end the process before that. */
    private fun keepProcessWhileReading(player: PlaybackCoordinator) {
        val broadcast = goAsync()
        if (!player.state.value.isLoading) player.reloadSongs()

        MainScope().launch {
            withTimeoutOrNull(MaxReadingMillis) { player.state.first { it.songs != null } }
            broadcast.finish()
        }
    }

    companion object {
        fun updateAll(context: Context, state: PlaybackState) {
            // It is null on a device without widgets.
            val manager: AppWidgetManager? = AppWidgetManager.getInstance(context)
            manager?.updateAppWidget(ComponentName(context, PlayerWidget::class.java), createViews(context, state))
        }

        fun createViews(context: Context, state: PlaybackState): RemoteViews {
            val layouts = WidgetLayouts(context, state)

            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                RemoteViews(layouts.bySize())
            } else {
                layouts.byOrientation()
            }
        }
    }
}

private class WidgetLayouts(private val context: Context, private val state: PlaybackState) {
    private val song = state.currentSong
    private val title = when {
        song != null -> song.name.toSystemText()
        state.songs == null -> context.getString(R.string.widget_open_app)
        else -> context.getString(R.string.no_song_found)
    }
    private val metrics = context.createConfigurationContext(
        Configuration(context.resources.configuration).apply { fontScale = fontScale.coerceAtMost(MaxFontScale) }
    ).resources.displayMetrics
    private val openApp = openAppIntent(context)
    private val previous = commandIntent(WidgetCommand.Previous)
    private val play = commandIntent(if (state.isPlaying) WidgetCommand.Pause else WidgetCommand.Play)
    private val next = commandIntent(WidgetCommand.Next)

    /** Android takes the closest of these sizes that fits, so the stack is there for both widths. */
    @RequiresApi(Build.VERSION_CODES.S)
    fun bySize(): Map<SizeF, RemoteViews> = buildMap {
        put(SizeF(180f, RowMinHeight), row(isNarrow = true))
        put(SizeF(270f, RowMinHeight), row())
        // The English text for no songs needs two lines here, and a large font more height for them.
        if (song == null) {
            put(SizeF(180f, maxOf(RowMinHeight, TwoLines * inDp(16f))), row(isNarrow = true, titleLines = 2))
        }

        // A row leaves little room for the title, so the stack takes over as soon as one line fits.
        val low = StackChrome + OneLine * inDp(16f)
        // The largest font keeps this below the wide layout, which has to be closer in a widget wide enough for it.
        val tall = StackChrome + TwoLines * inDp(16f)
        for (width in listOf(180f, 270f)) {
            put(SizeF(width, low), stack(titleLines = 1))
            put(SizeF(width, tall), stack(titleLines = 2))
        }

        put(SizeF(300f, WideMinHeight), wide(titleLines = 1))
        put(SizeF(300f, maxOf(WideMinHeight, WideChrome + TwoLines * inDp(18f))), wide(titleLines = 2))
    }

    /**
     * The resources hold the row for landscape. A pair of [RemoteViews] would do the same, but Android 7 makes new
     * views for a pair at every update, which loses a tap that is under way.
     */
    fun byOrientation() = layout(R.layout.widget_by_orientation, if (song == null) 2 else 1)

    @RequiresApi(Build.VERSION_CODES.S)
    private fun row(isNarrow: Boolean = false, titleLines: Int = 1) = layout(R.layout.widget_row, titleLines).apply {
        val padding = (4 * context.resources.displayMetrics.density).toInt()
        setViewPadding(R.id.widget_play, padding, padding, padding, padding)
        // Both widths set these, because Android keeps the views when a widget goes from one to the other.
        setViewVisibility(R.id.widget_disc, if (isNarrow) View.GONE else View.VISIBLE)
        setViewLayoutWidth(R.id.widget_buttons, if (isNarrow) 144f else 168f, TypedValue.COMPLEX_UNIT_DIP)
    }

    private fun stack(titleLines: Int) = layout(R.layout.widget_stack, if (song == null) 2 else titleLines)

    private fun wide(titleLines: Int) =
        layout(R.layout.widget_wide, if (song == null) 2 else titleLines, fontSize = 18f)

    private fun layout(
        layout: Int,
        titleLines: Int,
        fontSize: Float = 16f
    ) = RemoteViews(context.packageName, layout).apply {
        setTextViewText(R.id.widget_title, title)
        // The launcher would scale sp without the limit. Whole pixels, as Android takes them from a layout.
        val pixels = (inDp(fontSize) * metrics.density).roundToInt()
        setTextViewTextSize(R.id.widget_title, TypedValue.COMPLEX_UNIT_DIP, pixels / metrics.density)
        setInt(R.id.widget_title, "setMaxLines", titleLines)
        val buttons = if (song == null) View.GONE else View.VISIBLE
        setViewVisibility(R.id.widget_buttons, buttons)
        // Only the stack has it; Android skips an id that is not in the layout.
        setViewVisibility(R.id.widget_buttons_space, buttons)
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
        setOnClickPendingIntent(R.id.widget_previous, previous)
        setOnClickPendingIntent(R.id.widget_play, play)
        setOnClickPendingIntent(R.id.widget_next, next)
        setOnClickPendingIntent(android.R.id.background, openApp)
    }

    private fun inDp(fontSize: Float) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, fontSize, metrics) / metrics.density

    private fun commandIntent(command: WidgetCommand): PendingIntent {
        val intent = Intent(context, PlayerService::class.java)
            .setAction(command.name)
            .putExtra(PlayerService.EXTRA_SHOWN_SONG_ID, song?.id)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(context, 0, intent, flags)
        } else {
            PendingIntent.getService(context, 0, intent, flags)
        }
    }
}
