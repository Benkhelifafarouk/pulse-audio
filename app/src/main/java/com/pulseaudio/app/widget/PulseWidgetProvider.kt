package com.pulseaudio.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.media3.common.Player
import com.pulseaudio.app.R

/**
 * Snapshot rendered by the home-screen widget. Deliberately excludes playback position so the
 * periodic position ticker does not trigger widget redraws.
 */
data class WidgetSnapshot(
    val title: String? = null,
    val artist: String? = null,
    val isPlaying: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val hasQueue: Boolean = false,
)

/**
 * Home-screen widget with Play, Pause, classic Play/Pause toggle, Previous, Next, and Repeat.
 * Button taps go to [WidgetActionReceiver]; state changes are pushed by the observer in
 * `AppContainer` via [updateAll].
 */
class PulseWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val views = buildRemoteViews(context, lastSnapshot)
        appWidgetIds.forEach { appWidgetId ->
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    companion object {
        @Volatile
        private var lastSnapshot = WidgetSnapshot()

        /** Re-renders every placed widget with [snapshot]. Safe to call from any thread. */
        fun updateAll(context: Context, snapshot: WidgetSnapshot) {
            lastSnapshot = snapshot
            val appContext = context.applicationContext
            val manager = runCatching { AppWidgetManager.getInstance(appContext) }.getOrNull() ?: return
            val ids = runCatching {
                manager.getAppWidgetIds(ComponentName(appContext, PulseWidgetProvider::class.java))
            }.getOrNull() ?: return
            if (ids.isEmpty()) return
            val views = buildRemoteViews(appContext, snapshot)
            ids.forEach { appWidgetId ->
                runCatching { manager.updateAppWidget(appWidgetId, views) }
            }
        }

        private fun buildRemoteViews(context: Context, snapshot: WidgetSnapshot): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_pulse_audio)
            val title = snapshot.title?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.widget_empty_title)
            val subtitle = snapshot.artist?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.widget_empty_subtitle)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_subtitle, subtitle)

            // Classic play/pause toggle reflects the current state.
            views.setImageViewResource(
                R.id.widget_toggle,
                if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
            )
            views.setContentDescription(
                R.id.widget_toggle,
                context.getString(if (snapshot.isPlaying) R.string.widget_pause else R.string.widget_play),
            )

            // Repeat cycles off -> all -> one; icon and tint reflect the active mode.
            val repeatOne = snapshot.repeatMode == Player.REPEAT_MODE_ONE
            views.setImageViewResource(
                R.id.widget_repeat,
                if (repeatOne) R.drawable.ic_widget_repeat_one else R.drawable.ic_widget_repeat,
            )
            val repeatColor = if (snapshot.repeatMode != Player.REPEAT_MODE_OFF) {
                context.getColor(R.color.widget_accent)
            } else {
                context.getColor(R.color.widget_icon_muted)
            }
            views.setInt(R.id.widget_repeat, "setColorFilter", repeatColor)
            views.setContentDescription(
                R.id.widget_repeat,
                context.getString(
                    when (snapshot.repeatMode) {
                        Player.REPEAT_MODE_ONE -> R.string.widget_repeat_one
                        Player.REPEAT_MODE_ALL -> R.string.widget_repeat_all
                        else -> R.string.widget_repeat_off
                    },
                ),
            )

            bindAction(context, views, R.id.widget_play, WidgetActionReceiver.ACTION_PLAY)
            bindAction(context, views, R.id.widget_pause, WidgetActionReceiver.ACTION_PAUSE)
            bindAction(context, views, R.id.widget_toggle, WidgetActionReceiver.ACTION_TOGGLE)
            bindAction(context, views, R.id.widget_previous, WidgetActionReceiver.ACTION_PREVIOUS)
            bindAction(context, views, R.id.widget_next, WidgetActionReceiver.ACTION_NEXT)
            bindAction(context, views, R.id.widget_repeat, WidgetActionReceiver.ACTION_REPEAT)
            return views
        }

        private fun bindAction(context: Context, views: RemoteViews, viewId: Int, action: String) {
            val intent = Intent(context, WidgetActionReceiver::class.java).setAction(action)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                action.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(viewId, pendingIntent)
        }
    }
}
