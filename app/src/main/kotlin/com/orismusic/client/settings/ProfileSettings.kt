package com.orismusic.client.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

/**
 * Who the listener is on this phone: their name, an optional photo, and how the
 * little profile badge looks and behaves. Everything stays on the phone.
 */
object ProfileSettings {
    private var store: android.content.SharedPreferences? = null

    var name by mutableStateOf("")
        private set

    /** Drawn badge style when there is no photo: vinyl, rings, gradient, initial. */
    var discStyle by mutableStateOf("vinyl")
        private set

    /** Ring around the badge: none, accent, gradient. */
    var ringStyle by mutableStateOf("none")
        private set

    /** Whether the badge slowly spins on the profile page. */
    var spin by mutableStateOf(true)
        private set

    /** Whether the profile page shows the listening numbers. */
    var showStats by mutableStateOf(true)
        private set

    /** Whether the badge sits in the Home top bar. */
    var homeDisc by mutableStateOf(true)
        private set

    /** Bump when the photo changes so image caches reload it. */
    var photoStamp by mutableStateOf(0L)
        private set

    val hasPhoto: Boolean get() = photoStamp > 0L

    fun init(context: Context) {
        if (store != null) return
        val prefs = context.applicationContext.getSharedPreferences("profile", Context.MODE_PRIVATE)
        store = prefs
        name = prefs.getString("name", "").orEmpty()
        discStyle = prefs.getString("disc_style", "account").orEmpty().ifBlank { "account" }
        ringStyle = prefs.getString("ring_style", "none").orEmpty().ifBlank { "none" }
        spin = prefs.getBoolean("spin", true)
        showStats = prefs.getBoolean("show_stats", true)
        homeDisc = prefs.getBoolean("home_disc", true)
        photoStamp = if (photoFile(context).exists()) prefs.getLong("photo_stamp", 0L) else 0L
    }

    fun rename(value: String) {
        name = value.trim().take(24)
        store?.edit()?.putString("name", name)?.apply()
    }

    fun pickDiscStyle(value: String) {
        discStyle = value
        store?.edit()?.putString("disc_style", value)?.apply()
    }

    fun pickRingStyle(value: String) {
        ringStyle = value
        store?.edit()?.putString("ring_style", value)?.apply()
    }

    fun updateSpin(on: Boolean) {
        spin = on
        store?.edit()?.putBoolean("spin", on)?.apply()
    }

    fun updateShowStats(on: Boolean) {
        showStats = on
        store?.edit()?.putBoolean("show_stats", on)?.apply()
    }

    fun updateHomeDisc(on: Boolean) {
        homeDisc = on
        store?.edit()?.putBoolean("home_disc", on)?.apply()
    }

    fun photoFile(context: Context): File =
        File(context.applicationContext.filesDir, "profile_photo.jpg")

    /**
     * Keeps a square, small copy of the picked picture on the phone. Returns
     * false when the picture could not be read.
     */
    fun savePhoto(context: Context, uri: android.net.Uri): Boolean {
        val app = context.applicationContext
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            app.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 512 && bounds.outHeight / (sample * 2) >= 512) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val src = app.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return false
            // Cameras keep the shot's turn in the EXIF flags; bake it into the
            // copy, or a front-camera selfie comes out mirrored.
            val orientation = app.contentResolver.openInputStream(uri)?.use {
                android.media.ExifInterface(it).getAttributeInt(
                    android.media.ExifInterface.TAG_ORIENTATION,
                    android.media.ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: android.media.ExifInterface.ORIENTATION_NORMAL
            val turn = android.graphics.Matrix().apply {
                when (orientation) {
                    android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
                    android.media.ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
                    android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
                    android.media.ExifInterface.ORIENTATION_TRANSPOSE -> { setRotate(90f); postScale(-1f, 1f) }
                    android.media.ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
                    android.media.ExifInterface.ORIENTATION_TRANSVERSE -> { setRotate(-90f); postScale(-1f, 1f) }
                    android.media.ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-90f)
                }
            }
            val upright = if (turn.isIdentity) src else Bitmap.createBitmap(src, 0, 0, src.width, src.height, turn, true)
            val side = minOf(upright.width, upright.height)
            val square = Bitmap.createBitmap(upright, (upright.width - side) / 2, (upright.height - side) / 2, side, side)
            val out = Bitmap.createScaledBitmap(square, 512, 512, true)
            photoFile(app).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            if (upright != src) src.recycle()
            if (upright != square) upright.recycle()
            if (square != out) square.recycle()
            out.recycle()
            photoStamp = System.currentTimeMillis()
            store?.edit()?.putLong("photo_stamp", photoStamp)?.apply()
            true
        }.getOrDefault(false)
    }

    fun clearPhoto(context: Context) {
        photoFile(context).delete()
        photoStamp = 0L
        store?.edit()?.remove("photo_stamp")?.apply()
    }

    /** What to call the listener: their name, or a plain default. */
    val display: String get() = name.ifBlank { "Listener" }
}
