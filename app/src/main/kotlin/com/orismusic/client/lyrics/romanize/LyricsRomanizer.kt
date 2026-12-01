/*
 * Ported from the Metrolist project (GPL-3.0).
 * Origin: shared/src/commonMain/kotlin/com/metrolist/shared/api/lyrics/romanizer/LyricsRomanizer.kt
 * (KMP expect/actual flattened to Android; ktor download replaced with okhttp; event log dropped)
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.orismusic.client.lyrics.romanize

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import meow.nyx.glyphmind.DictionaryPack
import meow.nyx.glyphmind.DictionaryPacks
import meow.nyx.glyphmind.LyricsRomanizer as GlyphmindRomanizer
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit

object LyricsRomanizer {
    private val rules = GlyphmindRomanizer()
    private val httpClient =
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

    @Volatile private var stored: GlyphmindRomanizer? = null

    private fun engine(context: Context): GlyphmindRomanizer =
        stored ?: try {
            val dir = File(context.applicationContext.noBackupFilesDir, "glyphmind").absolutePath
            GlyphmindRomanizer(DictionaryPacks(dir) { pack -> downloadPack(pack) }).also { stored = it }
        } catch (_: Exception) {
            rules
        }

    suspend fun prepare(
        context: Context,
        fullText: String,
        enabledLanguages: Set<String>,
    ): Boolean =
        withContext(Dispatchers.Default) {
            try {
                engine(context).prepareDictionariesIfNeeded(fullText, enabledLanguages)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.tag("LyricsRomanizer").w(error, "Dictionary preparation failed")
                false
            }
        }

    fun needsDictionaries(
        fullText: String,
        enabledLanguages: Set<String>,
    ): Boolean = rules.requiredDictionaries(fullText, enabledLanguages).isNotEmpty()

    suspend fun romanize(
        context: Context,
        fullText: String,
        line: String,
        enabledLanguages: Set<String>,
        cyrillicByLine: Boolean,
    ): String? =
        withContext(Dispatchers.Default) {
            try {
                engine(context).romanize(fullText, line, enabledLanguages, cyrillicByLine)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                null
            }
        }

    fun stripAccents(text: String): String = rules.stripAccents(text)

    fun isPurelyLatinScript(text: String): Boolean = rules.isPurelyLatinScript(text)

    private fun downloadPack(pack: DictionaryPack): ByteArray {
        val request = Request.Builder().url(pack.url).build()
        httpClient.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "Dictionary request failed: ${response.code}" }
            val body = response.body ?: error("Empty dictionary body")
            val max = pack.size
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0L
            body.byteStream().use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    check(total <= max) { "Dictionary exceeds pinned size" }
                    out.write(buffer, 0, read)
                }
            }
            return out.toByteArray()
        }
    }
}
