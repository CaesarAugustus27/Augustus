package org.octavius.contentscript

import kotlinx.serialization.json.Json
import org.octavius.modules.games.model.SteamIgnore
import org.octavius.modules.games.parser.SteamStore

/**
 * Opis gry [appId] zignorowanej w sklepie Steama, jako JSON [SteamIgnore]. Zignorowanie podsłuchuje tło
 * wtyczki, a nazwę daje API sklepu, bo „Ignore” stoi w widokach o różnym układzie. `null`, gdy Steam nie
 * odpowiedział albo tej gry nie zna.
 */
suspend fun describeSteamStoreIgnore(appId: Int): String? {
    val body = fetchSteamApi(SteamStore.itemsUrl(listOf(appId))) ?: return null
    val name = SteamStore.parseItems(body).firstOrNull { it.appId == appId }?.name ?: return null
    return Json.encodeToString(SteamIgnore(appId, name))
}
