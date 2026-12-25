package com.pulseaudio.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.View
import android.widget.RemoteViews
import androidx.media3.common.Player
import com.pulseaudio.app.R
import com.pulseaudio.app.data.storage.PrivateStorageManager
import com.pulseaudio.app.domain.playback.SleepTimerMode
import java.io.File

/**
 * Home-screen widget: artwork, title, artist, a single Play/Pause toggle, Previous, Next,
 * Repeat, plus a quick Night/Stealth badge, a sleep-timer chip and a quick-trim chip.
 * Taps go to [WidgetActionReceiver]; state changes are pushed by the observer in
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

            bindArtwork(context, views, snapshot.artworkFileName)
            bindTransport(context, views, snapshot)
            bindNightBadge(context, views, snapshot)
            bindSleepTimerChip(context, views, snapshot)
            bindTrimChip(context, views, snapshot)
            return views
        }

        // -----------------------------------------------------------------------------------
        // Artwork
        // -----------------------------------------------------------------------------------

        private fun bindArtwork(context: Context, views: RemoteViews, fileName: String?) {
            val bitmap = loadArtwork(context, fileName)
            if (bitmap == null) {
                views.setViewVisibility(R.id.widget_artwork, View.GONE)
                views.setViewVisibility(R.id.widget_artwork_placeholder, View.VISIBLE)
            } else {
                views.setImageViewBitmap(R.id.widget_artwork, bitmap)
                views.setViewVisibility(R.id.widget_artwork, View.VISIBLE)
                views.setViewVisibility(R.id.widget_artwork_placeholder, View.GONE)
            }
        }

        /** Decodes the private artwork file downsampled for a ~64dp widget square. */
        private fun loadArtwork(context: Context, fileName: String?): Bitmap? {
            if (fileName.isNullOrBlank()) return null
            return runCatching {
                val file: File? = PrivateStorageManager(context).artworkFile(fileName)
                if (file == null || !file.isFile) return null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
                var sampleSize = 1
                while (bounds.outWidth / (sampleSize * 2) >= ARTWORK_TARGET_PX &&
                    bounds.outHeight / (sampleSize * 2) >= ARTWORK_TARGET_PX
                ) {
                    sampleSize *= 2
                }
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeFile(file.absolutePath, options)
            }.getOrNull()
        }

        // -----------------------------------------------------------------------------------
        // Transport row
        // -----------------------------------------------------------------------------------

        private fun bindTransport(context: Context, views: RemoteViews, snapshot: WidgetSnapshot) {
            views.setImageViewResource(
                R.id.widget_toggle,
                if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
            )
            views.setContentDescription(
                R.id.widget_toggle,
                context.getString(if (snapshot.isPlaying) R.string.widget_pause else R.string.widget_play),
            )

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

            bindAction(context, views, R.id.widget_toggle, WidgetActionReceiver.ACTION_TOGGLE)
            bindAction(context, views, R.id.widget_previous, WidgetActionReceiver.ACTION_PREVIOUS)
            bindAction(context, views, R.id.widget_next, WidgetActionReceiver.ACTION_NEXT)
            bindAction(context, views, R.id.widget_repeat, WidgetActionReceiver.ACTION_REPEAT)
        }

        // -----------------------------------------------------------------------------------
        // Quick Night/Stealth badge
        // -----------------------------------------------------------------------------------

        private fun bindNightBadge(context: Context, views: RemoteViews, snapshot: WidgetSnapshot) {
            val active = snapshot.nightActive
            views.setTextViewText(
                R.id.widget_night_label,
                context.getString(if (active) R.string.widget_night_on else R.string.widget_night_off),
            )
            val labelColor = if (active) context.getColor(R.color.widget_icon) else context.getColor(R.color.widget_icon_muted)
            views.setTextColor(R.id.widget_night_label, labelColor)
            views.setInt(R.id.widget_night_icon, "setColorFilter", labelColor)
            views.setInt(
                R.id.widget_night,
                "setBackgroundResource",
                if (active) R.drawable.widget_chip_active_bg else R.drawable.widget_chip_bg,
            )
            views.setContentDescription(
                R.id.widget_night,
                context.getString(if (active) R.string.widget_night_desc_on else R.string.widget_night_desc_off),
            )
            bindAction(context, views, R.id.widget_night, WidgetActionReceiver.ACTION_QUICK_NIGHT)
        }

        // -----------------------------------------------------------------------------------
        // Sleep-timer chip
        // -----------------------------------------------------------------------------------

        private fun bindSleepTimerChip(context: Context, views: RemoteViews, snapshot: WidgetSnapshot) {
            val active = snapshot.sleepTimerMode != SleepTimerMode.OFF
            val label = when (snapshot.sleepTimerMode) {
                SleepTimerMode.DURATION -> {
                    val minutes = snapshot.sleepTimerRemainingMinutes ?: snapshot.sleepTimerTotalMinutes ?: 0
                    context.getString(R.string.sleep_timer_minutes, minutes)
                }
                SleepTimerMode.END_OF_TRACK -> context.getString(R.string.widget_timer_end)
                SleepTimerMode.OFF -> context.getString(R.string.widget_timer_off)
            }
            val description = if (active) {
                context.getString(R.string.widget_timer_desc_active, label)
            } else {
                context.getString(R.string.widget_timer_desc_off)
            }
            views.setTextViewText(R.id.widget_timer_label, label)
            val textColor = if (active) context.getColor(R.color.widget_icon) else context.getColor(R.color.widget_icon_muted)
            views.setTextColor(R.id.widget_timer_label, textColor)
            views.setInt(
                R.id.widget_timer,
                "setBackgroundResource",
                if (active) R.drawable.widget_chip_active_bg else R.drawable.widget_chip_bg,
            )
            views.setContentDescription(R.id.widget_timer, description)
            bindAction(context, views, R.id.widget_timer, WidgetActionReceiver.ACTION_SLEEP_TIMER)
        }

        // -----------------------------------------------------------------------------------
        // Quick-trim chip
        // -----------------------------------------------------------------------------------

        private fun bindTrimChip(context: Context, views: RemoteViews, snapshot: WidgetSnapshot) {
            val hasTrack = snapshot.trackId != null
            val trim = snapshot.trackGainDb
            val active = hasTrack && trim <= TRIM_ACTIVE_THRESHOLD_DB
            val label = when {
                !hasTrack -> context.getString(R.string.widget_trim_off)
                trim > -3f -> context.getString(R.string.widget_trim_off)
                trim > -9f -> context.getString(R.string.widget_trim_soft)
                else -> context.getString(R.string.widget_trim_deep)
            }
            val description = when {
                !hasTrack -> context.getString(R.string.widget_trim_desc_off)
                trim > -3f -> context.getString(R.string.widget_trim_desc_off)
                trim > -9f -> context.getString(R.string.widget_trim_desc_soft)
                else -> context.getString(R.string.widget_trim_desc_deep)
            }
            views.setTextViewText(R.id.widget_trim_label, label)
            val textColor = if (active) context.getColor(R.color.widget_icon) else context.getColor(R.color.widget_icon_muted)
            views.setTextColor(R.id.widget_trim_label, textColor)
            views.setInt(
                R.id.widget_trim,
                "setBackgroundResource",
                if (active) R.drawable.widget_chip_active_bg else R.drawable.widget_chip_bg,
            )
            views.setContentDescription(R.id.widget_trim, description)
            bindAction(context, views, R.id.widget_trim, WidgetActionReceiver.ACTION_QUICK_TRIM)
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

        /** Widget artwork is rendered at ~64dp, so 256 px covers xxhdpi without bloat. */
        private const val ARTWORK_TARGET_PX = 256
        private const val TRIM_ACTIVE_THRESHOLD_DB = -0.5f
    }
}
