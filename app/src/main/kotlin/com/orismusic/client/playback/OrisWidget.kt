package com.orismusic.client.playback

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
/**
 * What the widgets show, chosen in Settings. Kept in one place so both the playback widget
 * and the settings page read the same values.
 */
object WidgetSettings {
    private const val PREFS = "widget"
    private var store: android.content.SharedPreferences? = null

    var showCover by androidx.compose.runtime.mutableStateOf(true)
    var showTitle by androidx.compose.runtime.mutableStateOf(true)
    var showArtist by androidx.compose.runtime.mutableStateOf(true)
    var showControls by androidx.compose.runtime.mutableStateOf(true)
    /** True: the album art fills the widget behind the text. False: the plain surface. */
    var artBackground by androidx.compose.runtime.mutableStateOf(false)

    fun read(context: Context): WidgetSettings {
        if (store == null) {
            val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            store = p
            showCover = p.getBoolean("show_cover", true)
            showTitle = p.getBoolean("show_title", true)
            showArtist = p.getBoolean("show_artist", true)
            showControls = p.getBoolean("show_controls", true)
            artBackground = p.getBoolean("art_background", false)
        }
        return this
    }

    fun save() {
        store?.edit()
            ?.putBoolean("show_cover", showCover)
            ?.putBoolean("show_title", showTitle)
            ?.putBoolean("show_artist", showArtist)
            ?.putBoolean("show_controls", showControls)
            ?.putBoolean("art_background", artBackground)
            ?.apply()
    }
}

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

    /** Resizing picks a different amount of the widget: a small one keeps the cover and a line. */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle,
    ) {
        render(context, manager, appWidgetId)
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
            val settings = WidgetSettings.read(context)
            val options = runCatching { manager.getAppWidgetOptions(id) }.getOrNull()
            val widthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
            val heightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 0
            // A small widget keeps the cover and one line; the transport needs the room a
            // wide one has, so it steps out rather than squeezing the title to nothing.
            val compact = (widthDp in 1..200) || (heightDp in 1..90)
            val views = RemoteViews(context.packageName, R.layout.widget_oris)
            views.setTextViewText(R.id.widget_title, State.title.ifBlank { "Oris" })
            views.setTextViewText(R.id.widget_artist, State.artist.ifBlank { if (State.hasItem) "" else "Nothing playing" })
            views.setViewVisibility(R.id.widget_cover, if (settings.showCover) android.view.View.VISIBLE else android.view.View.GONE)
            views.setViewVisibility(R.id.widget_title, if (settings.showTitle) android.view.View.VISIBLE else android.view.View.GONE)
            views.setViewVisibility(
                R.id.widget_artist,
                if (settings.showArtist && !compact) android.view.View.VISIBLE else android.view.View.GONE,
            )
            val transport = if (settings.showControls) android.view.View.VISIBLE else android.view.View.GONE
            views.setViewVisibility(R.id.widget_play_frame, transport)
            views.setViewVisibility(R.id.widget_prev, if (settings.showControls && !compact) android.view.View.VISIBLE else android.view.View.GONE)
            views.setViewVisibility(R.id.widget_next, if (settings.showControls && !compact) android.view.View.VISIBLE else android.view.View.GONE)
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
            val art = State.artwork
            val artBackdrop = settings.artBackground && !art.isNullOrBlank()
            views.setViewVisibility(R.id.widget_art, if (artBackdrop) android.view.View.VISIBLE else android.view.View.GONE)
            views.setViewVisibility(R.id.widget_scrim, if (artBackdrop) android.view.View.VISIBLE else android.view.View.GONE)
            if (art.isNullOrBlank()) {
                views.setImageViewResource(R.id.widget_cover, R.drawable.widget_cover_bg)
                manager.updateAppWidget(id, views)
                return
            }
            manager.updateAppWidget(id, views)

            val url = art
            scope.launch {
                val bmp = runCatching {
                    val request = ImageRequest.Builder(context).data(url).size(300).allowHardware(false).build()
                    (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
                }.getOrNull() ?: return@launch
                val partial = RemoteViews(context.packageName, R.layout.widget_oris)
                partial.setImageViewBitmap(R.id.widget_cover, bmp)
                if (artBackdrop) partial.setImageViewBitmap(R.id.widget_art, bmp)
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
