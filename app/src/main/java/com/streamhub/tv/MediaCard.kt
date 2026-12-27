package com.streamhub.tv

/**
 * A single card shown in a row, the grid, search results or favourites.
 * Cards either point at an Internet Archive item or at a live HLS stream.
 */
data class MediaCard(
    val id: String,
    val title: String,
    val year: String? = null,
    val imageUrl: String? = null,
    val liveUrl: String? = null,
    val subtitle: String? = null,
    val isLive: Boolean = false
)
