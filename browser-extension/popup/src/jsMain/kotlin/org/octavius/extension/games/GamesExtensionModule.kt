package org.octavius.extension.games

import kotlinx.serialization.json.Json
import org.octavius.extension.app.ExtensionModule
import org.octavius.modules.games.parser.SteamGamePageData
import org.octavius.navigation.Screen

object GamesExtensionModule : ExtensionModule {
    override val id: String = SteamGamePageData.MODULE_ID

    override fun createScreenFromJson(jsonData: String): Screen? =
        try {
            SteamGameScreen(Json.decodeFromString<SteamGamePageData>(jsonData))
        } catch (e: Exception) {
            println("Błąd deserializacji danych dla modułu $id: ${e.message}")
            null
        }
}
