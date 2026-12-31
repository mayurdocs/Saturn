package com.music.saturn.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.widget.RemoteViews
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.music.saturn.MainActivity
import com.music.saturn.R
import com.music.saturn.SaturnApplication
import com.music.saturn.domain.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Sleek, Apple Music-inspired Now Playing Home Screen Widget for SATURN.
 * Syncs automatically on track / artwork / play-state transitions with zero idle polling.
 */
class SaturnNowPlayingWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val state = (context.applicationContext as? SaturnApplication)
            ?.container?.playbackEngine?.state?.value
        pushUpdate(context, state?.currentSong, state?.isPlaying == true)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val engine = (context.applicationContext as? SaturnApplication)
            ?.container?.playbackEngine ?: return
        when (intent.action) {
            ACTION_TOGGLE -> engine.togglePlayPause()
            ACTION_NEXT -> engine.skipNext()
            ACTION_PREV -> engine.skipPrevious()
        }
    }

    companion object {
        private const val ACTION_TOGGLE = "com.music.saturn.widget.ACTION_TOGGLE"
        private const val ACTION_NEXT = "com.music.saturn.widget.ACTION_NEXT"
        private const val ACTION_PREV = "com.music.saturn.widget.ACTION_PREV"

        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        @Volatile
        private var cachedArtSongId: String? = null

        @Volatile
        private var cachedArtBitmap: Bitmap? = null

        @Volatile
        private var lastSignature: String? = null

        fun pushUpdate(context: Context, song: Song?, isPlaying: Boolean, force: Boolean = false) {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx)
            val component = ComponentName(appCtx, SaturnNowPlayingWidget::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            val sig = "${song?.id.orEmpty()}|${song?.title.orEmpty()}|${song?.artistName.orEmpty()}|${song?.artworkUrl.orEmpty()}|$isPlaying"
            if (!force && sig == lastSignature) return
            lastSignature = sig

            // Immediately render text + transport controls with cached artwork (or note placeholder).
            val artNow = if (song != null && song.id == cachedArtSongId) cachedArtBitmap else null
            val views = buildViews(appCtx, song, isPlaying, artNow)
            manager.updateAppWidget(ids, views)

            // Asynchronously fetch rounded artwork bitmap when track changes.
            if (song != null && song.id != cachedArtSongId) {
                val targetId = song.id
                widgetScope.launch {
                    val bmp = loadRoundedArtwork(appCtx, song)
                    if (bmp != null) {
                        cachedArtSongId = targetId
                        cachedArtBitmap = bmp
                        val refreshedIds = manager.getAppWidgetIds(component)
                        if (refreshedIds.isNotEmpty() && lastSignature?.startsWith("$targetId|") == true) {
                            manager.updateAppWidget(refreshedIds, buildViews(appCtx, song, isPlaying, bmp))
                        }
                    }
                }
            } else if (song == null) {
                cachedArtSongId = null
                cachedArtBitmap = null
            }
        }

        private fun buildViews(
            context: Context,
            song: Song?,
            isPlaying: Boolean,
            artwork: Bitmap?,
        ): RemoteViews {
            val rv = RemoteViews(context.packageName, R.layout.widget_now_playing)
            rv.setTextViewText(R.id.widget_title, song?.title?.takeIf { it.isNotBlank() } ?: context.getString(R.string.app_name))
            rv.setTextViewText(
                R.id.widget_artist,
                song?.artistName?.takeIf { it.isNotBlank() } ?: context.getString(R.string.widget_idle_subtitle),
            )
            rv.setImageViewResource(
                R.id.widget_play_pause,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
            )
            if (artwork != null) {
                rv.setImageViewBitmap(R.id.widget_art, artwork)
            } else {
                rv.setImageViewResource(R.id.widget_art, R.drawable.ic_widget_note)
            }

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                100,
                openAppIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            rv.setOnClickPendingIntent(R.id.widget_art, openPending)
            rv.setOnClickPendingIntent(R.id.widget_meta, openPending)

            rv.setOnClickPendingIntent(R.id.widget_prev, actionIntent(context, ACTION_PREV, 101))
            rv.setOnClickPendingIntent(R.id.widget_play_pause, actionIntent(context, ACTION_TOGGLE, 102))
            rv.setOnClickPendingIntent(R.id.widget_next, actionIntent(context, ACTION_NEXT, 103))
            return rv
        }

        private fun actionIntent(context: Context, action: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, SaturnNowPlayingWidget::class.java).apply { this.action = action }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }

        private suspend fun loadRoundedArtwork(context: Context, song: Song): Bitmap? {
            val sizePx = 192
            val model: Any? = song.artworkUrl?.takeIf { it.isNotBlank() } ?: song.artworkRes
            val raw: Bitmap? = when {
                model != null -> {
                    val req = ImageRequest.Builder(context)
                        .data(model)
                        .size(sizePx, sizePx)
                        .allowHardware(false)
                        .build()
                    runCatching { SingletonImageLoader.get(context).execute(req).image?.toBitmap() }.getOrNull()
                }
                else -> null
            } ?: song.artworkRes?.let { res ->
                runCatching { ResourcesCompat.getDrawable(context.resources, res, null)?.toBitmap(sizePx, sizePx) }.getOrNull()
            }
            if (raw == null) return null

            val scaled = Bitmap.createScaledBitmap(raw, sizePx, sizePx, true)
            val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            }
            canvas.drawRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), 36f, 36f, paint)
            if (scaled !== raw) scaled.recycle()
            return output
        }
    }
}
