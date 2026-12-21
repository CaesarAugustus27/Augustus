package org.octavius.modules.games.parser

import kotlinx.browser.window
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.octavius.modules.games.model.SteamGame
import org.octavius.shared.contract.ParsedData
import org.octavius.shared.contract.Parser

/** Gra ze strony gry w sklepie Steama albo na SteamDB, dla popupu. */
@Serializable
data class SteamGamePageData(
    override val source: String,
    val game: SteamGame
) : ParsedData {
    companion object {
        /** Moduł popupu, który przyjmuje te dane. */
        const val MODULE_ID = "games"
    }
}

/**
 * Strona gry w sklepie Steama (`/app/<appid>`) albo na SteamDB. appid jest w adresie, a resztę daje [describe] z
 * appid i nazwą z nagłówka strony SteamDB (w sklepie bez niej), tak samo jak przy ignorowaniu. Opis składa content
 * script, bo zapytania do API Steama wysyła za niego tło wtyczki.
 */
class SteamGamePageParser(
    private val describe: suspend (appId: Int, pageName: String?) -> SteamGame?
) : Parser<SteamGamePageData> {
    override val moduleId: String = SteamGamePageData.MODULE_ID

    override fun canParse(url: String): Boolean = appPage.containsMatchIn(url)

    override suspend fun parse(): ParsedData? {
        val match = appPage.find(window.location.href) ?: return null
        val onSteamDb = match.groupValues[1] == STEAMDB_HOST
        val appId = match.groupValues[2].toInt()
        val pageName = if (onSteamDb) SteamDbParser.ignoredGameName(appId) else null
        val game = describe(appId, pageName) ?: return null
        return SteamGamePageData(if (onSteamDb) "SteamDB" else "Steam", game)
    }

    override fun serialize(data: SteamGamePageData): String = Json.encodeToString(data)

    private companion object {
        const val STEAMDB_HOST = "steamdb.info"
        val appPage = Regex("""^https://(store\.steampowered\.com|steamdb\.info)/app/(\d+)""")
    }
}
