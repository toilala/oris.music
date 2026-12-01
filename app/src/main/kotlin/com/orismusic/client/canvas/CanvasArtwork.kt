/*
 * Ported from Echo Music (GPL-3.0): canvas/CanvasArtwork.kt
 * Copyright (C) 2024-2026 Echo Music contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.orismusic.client.canvas

data class CanvasArtwork(
    val name: String? = null,
    val artist: String? = null,
    val animated: String? = null,
    val videoUrl: String? = null,
    val clipStartMs: Long? = null,
    val clipEndMs: Long? = null,
) {
    val preferredAnimationUrl: String? get() = animated ?: videoUrl
}
