package com.example.onespace.core.datastore

import com.example.onespace.domain.session.repository.ReadingPosition

/**
 * DataStore has no map type; each article position is one "id|index|offset" entry in a string set.
 * Article ids are short and contain no '|' (n1, v1, ...).
 */
internal object ReadingPositionCodec {

    fun decode(entries: Set<String>): Map<String, ReadingPosition> = entries.mapNotNull { entry ->
        val parts = entry.split('|', limit = 3)
        if (parts.size != 3) return@mapNotNull null
        val index = parts[1].toIntOrNull() ?: return@mapNotNull null
        val offset = parts[2].toIntOrNull() ?: return@mapNotNull null
        if (parts[0].isBlank()) return@mapNotNull null
        parts[0] to ReadingPosition(index.coerceAtLeast(0), offset.coerceAtLeast(0))
    }.toMap()

    fun encode(articleId: String, position: ReadingPosition): String =
        "$articleId|${position.index.coerceAtLeast(0)}|${position.offset.coerceAtLeast(0)}"

    /** Replaces the entry for [articleId] and keeps every other article's position. */
    fun withPosition(entries: Set<String>, articleId: String, position: ReadingPosition): Set<String> =
        entries.filterNot { it.substringBefore('|') == articleId }.toSet() + encode(articleId, position)
}
