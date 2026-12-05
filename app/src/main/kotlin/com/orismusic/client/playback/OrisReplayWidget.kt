package com.orismusic.client.playback

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.orismusic.client.MainActivity
import com.orismusic.client.R
import com.orismusic.client.library.LibraryStore
import com.orismusic.client.library.PlaylistStore
import com.orismusic.client.library.listeningStats
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The home-screen scoreboard: the song with the most counted starts and its cover.
 * Counts come from the same local log Replay reads, so the widget and the screen
 * always agree. The service asks for a redraw whenever a new song starts.
 */
class OrisReplayWidget : AppWidgetProvider() {

    object State {
        @Volatile var title: String = ""
        @Volatile var sub: String = ""
        @Volatile var artwork: String? = null
        @Volatile var counted: Boolean = false
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refreshState(context)
        ids.forEach { render(context, manager, it) }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

        /** Recompute the leaders from the local stores and redraw every instance. */
        fun pushUpdate(context: Context) {
            val app = context.applicationContext
            refreshState(app)
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, OrisReplayWidget::class.java))
            ids.forEach { render(app, manager, it) }
        }

        private fun refreshState(context: Context) {
            runCatching {
                val store = LibraryStore.get(context)
                val playlists = runCatching { PlaylistStore.get(context).playlists.value }.getOrDefault(emptyList())
                val stats = listeningStats(
                    store.playCounts.value,
                    store.history.value + store.liked.value + playlists.flatMap { it.songs },
                    top = 1,
                )
                val top = stats.topSongs.firstOrNull()
                if (top == null || stats.totalStarts == 0) {
                    State.title = "No plays yet"
                    State.sub = "Play a few songs"
                    State.artwork = null
                    State.counted = false
                } else {
                    State.title = top.song.title
                    State.sub = top.song.artist + " · " + top.starts + " plays"
                    State.artwork = top.song.thumbnail?.ifBlank { null }
                    State.counted = true
                }
            }
        }

        private fun render(context: Context, manager: AppWidgetManager, id: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_replay)
            views.setTextViewText(R.id.replay_label, if (State.counted) "Most played" else "Replay")
            views.setTextViewText(R.id.replay_title, State.title.ifBlank { "No plays yet" })
            views.setTextViewText(R.id.replay_sub, State.sub)
            views.setOnClickPendingIntent(
                R.id.replay_root,
                PendingIntent.getActivity(
                    context, 0, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            if (State.artwork.isNullOrBlank()) {
                views.setImageViewResource(R.id.replay_cover, R.drawable.widget_cover_bg)
                manager.updateAppWidget(id, views)
                return
            }
            manager.updateAppWidget(id, views)

            val art = State.artwork ?: return
            scope.launch {
                val bmp = runCatching {
                    val request = ImageRequest.Builder(context).data(art).size(300).allowHardware(false).build()
                    (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
                }.getOrNull() ?: return@launch
                val partial = RemoteViews(context.packageName, R.layout.widget_replay)
                partial.setImageViewBitmap(R.id.replay_cover, bmp)
                manager.partiallyUpdateAppWidget(id, partial)
            }
        }
    }
}
