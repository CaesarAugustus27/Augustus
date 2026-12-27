package org.octavius.domain.asian

import io.github.octaviusframework.annotation.PgEnumType

/** Strona, z której pochodzi identyfikator serii w `asian_media.title_external_ids`. */
@PgEnumType
enum class SourceSite {
    NovelUpdates,
    MangaUpdates;

    /** Adres strony serii. NovelUpdates sam przekierowuje z `sid` na adres z nazwą serii. */
    fun seriesUrl(id: String): String = when (this) {
        NovelUpdates -> "https://www.novelupdates.com/?p=$id"
        MangaUpdates -> "https://www.mangaupdates.com/series/$id"
    }
}
