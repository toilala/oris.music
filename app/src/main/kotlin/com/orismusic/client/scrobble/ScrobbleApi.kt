/*
 * Ported from the Metrolist project (GPL-3.0).
 * Origin: shared/src/commonMain/kotlin/com/metrolist/shared/api/ScrobbleHttp.kt
 * and shared/src/commonMain/kotlin/com/metrolist/shared/api/ScrobbleApiException.kt
 * (kotlinx-datetime Retry-After parsing replaced with java.time)
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.orismusic.client.scrobble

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
