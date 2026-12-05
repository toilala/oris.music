package com.orismusic.client.playback

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.orismusic.client.MainActivity
import com.orismusic.client.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The Home-screen widget: the song that is playing, its cover, and the transport.
 * OrisMediaService keeps [State] fresh and asks for a redraw on every change; the
 * buttons reach the player through a short-lived MediaController.
 */
class OrisWidget : AppWidgetProvider() {

    /** What the widget last heard from the player. */
    object State {
        @Volatile var title: String = ""
        @Volatile var artist: String = ""
        @Volatile var artwork: String? = null
        @Volatile var playing: Boolean = false
        @Volatile var hasItem: Boolean = false
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { render(context, manager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_PLAY_PAUSE -> transport(context) { if (it.isPlaying) it.pause() else it.play() }
            ACTION_NEXT -> transport(context) { it.seekToNext() }
            ACTION_PREV -> transport(context) { it.seekToPrevious() }
        }
    }

    private fun transport(context: Context, command: (MediaController) -> Unit) {
        val app = context.applicationContext
        val token = SessionToken(app, ComponentName(app, OrisMediaService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener({
            runCatching {
                val controller = future.get()
                runCatching { command(controller) }
                controller.release()
            }
        }, ContextCompat.getMainExecutor(app))
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.orismusic.client.widget.PLAY_PAUSE"
        const val ACTION_NEXT = "com.orismusic.client.widget.NEXT"
        const val ACTION_PREV = "com.orismusic.client.widget.PREV"

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

        /** Redraw every instance; the service calls this on song and play-state changes. */
        fun pushUpdate(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, OrisWidget::class.java))
            ids.forEach { render(app, manager, it) }
        }

        private fun render(context: Context, manager: AppWidgetManager, id: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_oris)
            views.setTextViewText(R.id.widget_title, State.title.ifBlank { "Oris" })
            views.setTextViewText(R.id.widget_artist, State.artist.ifBlank { if (State.hasItem) "" else "Nothing playing" })
            views.setImageViewResource(R.id.widget_play, if (State.playing) R.drawable.ic_widget_pause else R.drawable.ic_widget_play)
            views.setOnClickPendingIntent(R.id.widget_play, action(context, ACTION_PLAY_PAUSE, 1))
            views.setOnClickPendingIntent(R.id.widget_next, action(context, ACTION_NEXT, 2))
            views.setOnClickPendingIntent(R.id.widget_prev, action(context, ACTION_PREV, 3))
            views.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(
                    context, 0, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            if (State.artwork.isNullOrBlank()) {
                views.setImageViewResource(R.id.widget_cover, R.drawable.widget_cover_bg)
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
                val partial = RemoteViews(context.packageName, R.layout.widget_oris)
                partial.setImageViewBitmap(R.id.widget_cover, bmp)
                manager.partiallyUpdateAppWidget(id, partial)
            }
        }

        private fun action(context: Context, name: String, req: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context, req, Intent(context, OrisWidget::class.java).setAction(name),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}
