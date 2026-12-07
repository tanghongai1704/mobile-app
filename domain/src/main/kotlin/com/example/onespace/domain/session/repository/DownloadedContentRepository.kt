package com.example.onespace.domain.session.repository

import kotlinx.coroutines.flow.Flow

/** F-VID-07 / F-MUS-12: one entry per "downloaded" content item (video | music | news). */
data class DownloadedContent(
    val contentId: String,
    val type: String,
    val title: String,
    val subtitle: String
)

/** Result of a download tap, so the UI can confirm only what really happened. */
data class DownloadOutcome(
    val contentId: String,
    /** true when the item was added, false when it was removed. */
    val added: Boolean,
    /** false when the file could not be saved (offline, server error). */
    val ok: Boolean
)

interface DownloadedContentRepository {
    fun observeAll(): Flow<List<DownloadedContent>>
    fun observeByType(type: String): Flow<List<DownloadedContent>>
    /**
     * Saves the item (and, for video/music, its file). Returns false when the file could not be
     * saved: callers must not claim the item is available offline in that case.
     */
    suspend fun add(contentId: String, type: String, title: String, subtitle: String): Boolean
    suspend fun remove(contentId: String)
}
