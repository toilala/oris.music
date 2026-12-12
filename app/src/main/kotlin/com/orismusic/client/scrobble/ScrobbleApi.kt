/*
 * (kotlinx-datetime Retry-After parsing replaced with java.time)
 */

package com.orismusic.client.scrobble

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class ScrobbleApiException(
    message: String,
    val disposition: ScrobbleFailureDisposition,
    val statusCode: Int? = null,
    val retryAfterMs: Long? = null,
    val apiErrorCode: Int? = null,
) : Exception(message) {
    val retryable: Boolean get() = disposition == ScrobbleFailureDisposition.RETRY

    constructor(message: String, retryable: Boolean) : this(
        message,
        if (retryable) ScrobbleFailureDisposition.RETRY else ScrobbleFailureDisposition.PERMANENT,
    )
}

enum class ScrobbleFailureDisposition { RETRY, PERMANENT, AUTHENTICATION }

internal fun scrobbleStatusDisposition(statusCode: Int): ScrobbleFailureDisposition =
    when {
        statusCode == 401 || statusCode == 403 -> ScrobbleFailureDisposition.AUTHENTICATION
        statusCode in setOf(408, 425, 429) || statusCode >= 500 -> ScrobbleFailureDisposition.RETRY
        else -> ScrobbleFailureDisposition.PERMANENT
    }

internal fun parseRetryAfter(value: String?): Long? {
    val text = value?.trim().orEmpty()
    text.toLongOrNull()?.let { return it.coerceAtLeast(0L) * 1000L }
    val instant =
        runCatching {
            java.time.ZonedDateTime.parse(text, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()
        }.getOrNull() ?: return null
    return (instant.toEpochMilli() - System.currentTimeMillis()).coerceAtLeast(0L)
}


/**
 * Last.fm's scrobbling API, signed with the key and secret from the listener's own registered
 * Last.fm application. There is no shared key to ship: without his, nothing here can be called,
 * so the settings page asks him for both and the app runs the authorise handshake itself.
 */
object LastFm {
    const val API_ROOT = "https://ws.audioscrobbler.com/2.0/"
    private const val AUTH_URL = "https://www.last.fm/api/auth/"

    data class Session(val username: String, val key: String)

    fun authUrl(apiKey: String, token: String): String =
        AUTH_URL + "?api_key=" + encode(apiKey) + "&token=" + encode(token)

    private fun encode(value: String): String = java.net.URLEncoder.encode(value, "UTF-8")

    private fun md5Hex(text: String): String {
        val digest = java.security.MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
        val out = StringBuilder(digest.size * 2)
        for (byte in digest) out.append(String.format("%02x", byte))
        return out.toString()
    }

    /** Last.fm signs the parameters sorted by name, concatenated with no separators, plus the secret. */
    private fun signature(params: Map<String, String>, secret: String): String =
        md5Hex(params.toSortedMap().entries.joinToString("") { it.key + it.value } + secret)

    private suspend fun post(
        params: Map<String, String>,
        apiKey: String,
        secret: String,
    ): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val full = params.toMutableMap()
        full["api_key"] = apiKey
        full["api_sig"] = signature(params, secret)
        full["format"] = "json"
        val body = full.entries.joinToString("&") { encode(it.key) + "=" + encode(it.value) }
        val connection = (java.net.URL(API_ROOT).openConnection() as java.net.HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
        }
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val text = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { reader -> reader.readText() }.orEmpty()
            if (status !in 200..299) {
                throw ScrobbleApiException("Last.fm answered $status", scrobbleStatusDisposition(status), status)
            }
            text
        } finally {
            connection.disconnect()
        }
    }

    private fun ensureOk(text: String): String {
        val body = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()
        val code = body?.get("error")?.jsonPrimitive?.content?.toIntOrNull()
        if (code != null) {
            val message = body["message"]?.jsonPrimitive?.content ?: "Last.fm rejected the request"
            val disposition = when (code) {
                9, 10, 13, 26 -> ScrobbleFailureDisposition.AUTHENTICATION
                11, 16, 29 -> ScrobbleFailureDisposition.RETRY
                else -> ScrobbleFailureDisposition.PERMANENT
            }
            throw ScrobbleApiException(message, disposition, null, null, code)
        }
        return text
    }

    suspend fun requestToken(apiKey: String, secret: String): Result<String> = runCatching {
        val text = ensureOk(post(mapOf("method" to "auth.getToken"), apiKey, secret))
        Json.parseToJsonElement(text).jsonObject["token"]?.jsonPrimitive?.content
            ?: throw ScrobbleApiException("Last.fm did not return a token", ScrobbleFailureDisposition.PERMANENT)
    }

    suspend fun createSession(apiKey: String, secret: String, token: String): Result<Session> = runCatching {
        val text = ensureOk(post(mapOf("method" to "auth.getSession", "token" to token), apiKey, secret))
        val session = Json.parseToJsonElement(text).jsonObject["session"]?.jsonObject
            ?: throw ScrobbleApiException("Last.fm did not return a session", ScrobbleFailureDisposition.PERMANENT)
        val name = session["name"]?.jsonPrimitive?.content.orEmpty()
        val key = session["key"]?.jsonPrimitive?.content.orEmpty()
        if (name.isBlank() || key.isBlank()) {
            throw ScrobbleApiException("Last.fm returned an incomplete session", ScrobbleFailureDisposition.PERMANENT)
        }
        Session(name, key)
    }

    suspend fun updateNowPlaying(
        apiKey: String,
        secret: String,
        sessionKey: String,
        artist: String,
        track: String,
        album: String? = null,
        duration: Long? = null,
    ): Result<Unit> = runCatching {
        val params = mutableMapOf(
            "method" to "track.updateNowPlaying",
            "sk" to sessionKey,
            "artist" to artist,
            "track" to track,
        )
        album?.takeIf { it.isNotBlank() }?.let { params["album"] = it }
        duration?.takeIf { it > 0L }?.let { params["duration"] = it.toString() }
        ensureOk(post(params, apiKey, secret))
    }

    suspend fun scrobble(
        apiKey: String,
        secret: String,
        sessionKey: String,
        artist: String,
        track: String,
        timestamp: Long,
        album: String? = null,
        duration: Long? = null,
    ): Result<Unit> = runCatching {
        val params = mutableMapOf(
            "method" to "track.scrobble",
            "sk" to sessionKey,
            "artist" to artist,
            "track" to track,
            "timestamp" to timestamp.toString(),
        )
        album?.takeIf { it.isNotBlank() }?.let { params["album"] = it }
        duration?.takeIf { it > 0L }?.let { params["duration"] = it.toString() }
        ensureOk(post(params, apiKey, secret))
    }
}
