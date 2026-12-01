package com.orismusic.client.scrobble

/** The service registers its manager here so settings screens can poke it after edits. */
object ScrobbleReporter {
    @Volatile var manager: ScrobbleManager? = null
}
