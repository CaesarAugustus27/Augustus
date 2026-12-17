package org.octavius.contentscript

import kotlinx.serialization.json.Json
import org.octavius.modules.games.model.SteamIgnore
import org.octavius.modules.games.parser.SteamStore

/**
 * Opis gry [appId] zignorowanej na SteamDB albo w sklepie Steama, jako JSON [SteamIgnore]. Tagi i deskryptory treści
 * daje API sklepu, a nazwę [pageName] ze strony SteamDB albo, w sklepie, też API, bo „Ignore” stoi tam w widokach o
 * różnym układzie. Gdy Steam nie odpowie, gra idzie z samą nazwą ze strony, bez kategorii. `null`, gdy nazwy nie ma
 * skąd wziąć.
 */
suspend fun describeSteamIgnore(appId: Int, pageName: String? = null): String? {
    val item = fetchSteamApi(SteamStore.itemsUrl(listOf(appId)))
        ?.let(SteamStore::parseItems)
        ?.firstOrNull { it.appId == appId }
    val name = pageName ?: item?.name ?: return null
    val tagNames = if (item == null) emptyMap() else steamTagNames.await()
    val tags = item?.tagIds.orEmpty().mapNotNull { tagNames[it] }
    return Json.encodeToString(SteamIgnore(appId, name, tags, item?.contentDescriptorIds.orEmpty()))
}
