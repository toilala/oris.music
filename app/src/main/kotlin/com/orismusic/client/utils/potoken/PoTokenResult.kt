package com.orismusic.client.utils.potoken

/**
 * The two tokens produced by one BotGuard minting cycle.
 *
 * in the player request, and the **video**-bound token is the one googlevideo wants on the stream
 * this, so the field names describe where each token goes rather than what it was minted from.
 */
class PoTokenResult(
    /** Minted from the session id. Sent in the player request's `serviceIntegrityDimensions`. */
    val playerRequestPoToken: String,
    /** Minted from the video id. Appended to the stream url as `pot=`. */
    val streamingDataPoToken: String,
)