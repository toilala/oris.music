/*
 * Updates Oris from its own releases page, so nobody has to go looking for the APK.
 *
 * Shape follows the players we compared against: a check that only offers something newer, a
 * sheet with what changed, a download with visible progress, and an install the user confirms
 * in the system dialog. Nothing here installs anything on its own, and nothing pretends to be
 * another app.
 */

package com.orismusic.client.utils

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object OrisUpdater {
    private const val OWNER = "toilala"
    private const val REPO = "oris.music"
    private const val PREFS = "updater"
    private const val LAST_CHECK = "last_check_ms"
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    /** One published build, as its release page describes it. */
    data class Release(
        val version: String,
        val notes: List<String>,
        val apkUrl: String,
        val sizeBytes: Long,
    )

    sealed interface State {
        data object Idle : State
        data object Checking : State
        data class Newer(val release: Release) : State
        data class Current(val version: String) : State
        data class Failed(val reason: String) : State
    }

    fun currentVersion(context: Context): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull() ?: "dev"

    private fun currentCode(context: Context): Long = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
    }.getOrDefault(0L)

    /** True when [remote] is a later version than [current]; both are dotted names, tags allowed. */
    fun isNewer(remote: String, current: String): Boolean {
        fun parts(value: String) = value.trim().removePrefix("v").substringBefore('-').split('.')
            .map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val r = parts(remote)
        val c = parts(current)
        for (i in 0 until maxOf(r.size, c.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = c.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    /** Once a day on its own; the manual row checks whenever it is tapped. */
    fun shouldCheckAutomatically(context: Context): Boolean {
        val last = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(LAST_CHECK, 0L)
        return System.currentTimeMillis() - last > DAY_MS
    }

    private fun markChecked(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong(LAST_CHECK, System.currentTimeMillis()).apply()
    }

    suspend fun check(context: Context): State = withContext(Dispatchers.IO) {
        markChecked(context)
        val current = currentVersion(context)
        try {
            val body = get("https://api.github.com/repos/$OWNER/$REPO/releases")
            val array = JSONArray(body)
            var best: Release? = null
            for (i in 0 until array.length()) {
                val release = array.getJSONObject(i)
                // Drafts and pre-releases are never offered: our releases are plain versioned ones.
                if (release.optBoolean("draft") || release.optBoolean("prerelease")) continue
                val version = release.optString("tag_name").removePrefix("v")
                if (version.isBlank()) continue
                val assets = release.optJSONArray("assets") ?: continue
                var url: String? = null
                var size = 0L
                for (j in 0 until assets.length()) {
                    val asset = assets.getJSONObject(j)
                    if (asset.optString("name") == "Oris-v$version.apk") {
                        url = asset.optString("browser_download_url")
                        size = asset.optLong("size")
                    }
                }
                val apkUrl = url ?: continue
                if (best == null || isNewer(version, best.version)) {
                    best = Release(version, notes(release.optString("body")), apkUrl, size)
                }
            }
            val found = best
            when {
                found == null -> State.Current(current)
                isNewer(found.version, current) -> State.Newer(found)
                else -> State.Current(current)
            }
        } catch (t: Throwable) {
            // Never report a failed check as being up to date.
            State.Failed(t.message?.take(120) ?: t.javaClass.simpleName)
        }
    }

    /** The first paragraph of the release body, stripped of markdown, one line per bullet. */
    private fun notes(body: String?): List<String> {
        if (body.isNullOrBlank()) return emptyList()
        val lines = body.split('\n').map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { it.removePrefix("#").trim().removePrefix("- ").removePrefix("* ").replace("**", "").replace("`", "") }
            .filter { it.isNotEmpty() }
        return lines.take(8)
    }

    suspend fun download(context: Context, release: Release, onProgress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val target = File(dir, "Oris-v${release.version}.apk")
            if (target.exists() && target.length() > 0) { onProgress(100); return@withContext target }
            val connection = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Oris")
            }
            val total = connection.contentLengthLong.coerceAtLeast(release.sizeBytes)
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var written = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        written += read
                        if (total > 0) onProgress(((written * 100) / total).toInt().coerceIn(0, 100))
                    }
                }
            }
            connection.disconnect()
            onProgress(100)
            target
        }

    /** The version code inside the downloaded file, so an older build can never replace a newer one. */
    fun apkVersionCode(context: Context, file: File): Long = runCatching {
        val info = context.packageManager.getPackageArchiveInfo(file.absolutePath, 0) ?: return 0L
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
    }.getOrDefault(0L)

    /** True when the system will let us hand an APK to its installer. */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            context.startActivity(
                Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    /**
     * Hands the APK to the system installer. The user confirms in the system dialog; nothing is
     * installed silently. Returns false when the file is older than the running build.
     */
    fun install(context: Context, file: File): Boolean {
        if (apkVersionCode(context, file) <= currentCode(context)) return false
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            file.inputStream().use { input -> session.openWrite("oris.apk", 0, file.length()).use { out -> input.copyTo(out) } }
            val done = PendingIntent.getBroadcast(
                context, sessionId,
                Intent(context, InstallResultReceiver::class.java).setPackage(context.packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            session.commit(done.intentSender)
        }
        return true
    }

    private fun get(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Oris")
        }
        return try {
            if (connection.responseCode !in 200..299) error("GitHub answered ${connection.responseCode}")
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
