package org.octavius.modules.asian.parser

import kotlinx.browser.window
import kotlinx.coroutines.await
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.octavius.domain.asian.PublicationLanguage
import org.octavius.domain.asian.PublicationType
import org.octavius.domain.asian.SourceSite
import org.octavius.modules.asian.model.AsianPublicationData
import org.octavius.modules.asian.model.ExternalId
import org.octavius.shared.contract.ParsedData
import org.octavius.shared.contract.Parser

/**
 * Parser strony serii na MangaUpdates. Dane bierze z API, które strona wystawia pod własnym adresem: lista
 * kategorii w HTML-u jest niepełna, bo część czeka pod „Show all”, a typ zależy od kategorii.
 */
object MangaUpdatesParser : Parser<AsianPublicationData> {

    // Identyfikator serii w adresie to jej numer z API zapisany w base36.
    private val seriesUrl = Regex("mangaupdates\\.com/series/([0-9a-z]+)")
    private val novelSuffix = Regex("\\s*\\(novel\\)$", RegexOption.IGNORE_CASE)
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    override val moduleId: String = AsianPublicationData.MODULE_ID

    override fun canParse(url: String): Boolean = seriesUrl.containsMatchIn(url)

    override fun serialize(data: AsianPublicationData): String = Json.encodeToString(data)

    override suspend fun parse(): ParsedData? {
        val seriesId = seriesUrl.find(window.location.href)?.groupValues?.get(1) ?: return null
        val response = window.fetch("/api/v1/series/${seriesId.toLong(36)}").await()
        if (!response.ok) return null
        val body = response.text().await()
        val series = json.decodeFromString<Series>(body)

        return AsianPublicationData(
            source = "MangaUpdates",
            titles = series.titles
                .map { it.replace(novelSuffix, "").trim() }
                .filter { it.isNotBlank() && it.isPrimarilyLatinScript() }
                .distinct(),
            type = series.publicationType,
            language = series.language,
            externalId = ExternalId(SourceSite.MangaUpdates, seriesId)
        )
    }

    /** Czy tekst nie ma znaków żadnego z popularnych pism niełacińskich. */
    private fun String.isPrimarilyLatinScript(): Boolean = none { char ->
        char.isKana() || char.isHanzi() || char.isHangul() || when (char.code) {
            in 0x0400..0x04FF -> true // Cyrylica
            in 0x0E00..0x0E7F -> true // Tajski
            in 0x0530..0x058F -> true // Ormiański
            else -> false
        }
    }
}

/** Seria z odpowiedzi API; [type] to typ z MangaUpdates, a [publicationType] nasz. */
@Serializable
private class Series(
    private val title: String,
    private val type: String = "",
    private val associated: List<AssociatedName> = emptyList(),
    private val categories: List<Category> = emptyList()
) {
    val titles: List<String> get() = listOf(title) + associated.map { it.title }

    /**
     * Typ komiksu mówi, skąd jest. Powieść i komiks oznaczony krajem spoza tej trójki (np. OEL) poznajemy po
     * piśmie tytułów. Koreańska seria miewa też tytuł japoński, a chińska koreański, dlatego kana wyklucza
     * chiński, a same znaki chińskie idą przed hangulem.
     */
    val language: PublicationLanguage
        get() = when (type) {
            "Manga", "Doujinshi" -> PublicationLanguage.Japanese
            "Manhwa" -> PublicationLanguage.Korean
            "Manhua" -> PublicationLanguage.Chinese
            else -> {
                val letters = titles.joinToString("")
                when {
                    letters.any(Char::isHanzi) && letters.none(Char::isKana) -> PublicationLanguage.Chinese
                    letters.any(Char::isHangul) -> PublicationLanguage.Korean
                    else -> PublicationLanguage.Japanese
                }
            }
        }

    /**
     * Webtoon to komiks kolorowy i ciągły. Koreańskie i chińskie są takie, chyba że MangaUpdates oznacza je
     * jako czarno-białe, a japońskie tylko wtedy, gdy kategorie potwierdzają jedno i drugie. Rodzaju powieści
     * MangaUpdates nie podaje: japońskie to zwykle light novel, pozostałe web novel.
     */
    val publicationType: PublicationType
        get() {
            val names = categories.map { it.category }
            val fullColor = "Full Color" in names
            val longStrip = "Webtoon/Webcomic" in names || "Long Strip" in names
            val blackAndWhite = "Black and White Webtoon/Webcomic" in names && !fullColor
            return when (language) {
                PublicationLanguage.Japanese -> when {
                    type == "Novel" -> PublicationType.LightNovel
                    fullColor && longStrip -> PublicationType.Webtoon
                    else -> PublicationType.Manga
                }
                PublicationLanguage.Korean -> when {
                    type == "Novel" -> PublicationType.WebNovel
                    blackAndWhite -> PublicationType.Manhwa
                    else -> PublicationType.Webtoon
                }
                PublicationLanguage.Chinese -> when {
                    type == "Novel" -> PublicationType.WebNovel
                    blackAndWhite -> PublicationType.Manhua
                    else -> PublicationType.Webtoon
                }
            }
        }

    @Serializable
    class AssociatedName(val title: String)

    @Serializable
    class Category(val category: String)
}

private fun Char.isKana() = code in 0x3040..0x30FF

private fun Char.isHanzi() = code in 0x4E00..0x9FBF

private fun Char.isHangul() = code in 0xAC00..0xD7AF
