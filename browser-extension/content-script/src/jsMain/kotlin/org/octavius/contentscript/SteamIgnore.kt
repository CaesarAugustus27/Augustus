package org.octavius.contentscript

import org.octavius.modules.games.model.SteamGame
import org.octavius.modules.games.parser.SteamStore

/**
 * Opis gry [appId] ze Steama: zignorowanej na SteamDB albo w sklepie Steama, albo ze strony gry dla popupu. Tagi i
 * deskryptory treści daje API sklepu, a nazwę [pageName] ze strony SteamDB albo, w sklepie, też API, bo „Ignore”
 * stoi tam w widokach o różnym układzie. Gdy Steam nie odpowie, gra idzie z samą nazwą ze strony, bez kategorii.
 * `null`, gdy nazwy nie ma skąd wziąć.
 */
suspend fun describeSteamGame(appId: Int, pageName: String? = null): SteamGame? {
    val item = fetchSteamApi(SteamStore.itemsUrl(listOf(appId)))
        ?.let(SteamStore::parseItems)
        ?.firstOrNull { it.appId == appId }
    val name = pageName ?: item?.name ?: return null
    val tagNames = if (item == null) emptyMap() else steamTagNames.await()
    val tags = item?.tagIds.orEmpty().mapNotNull { tagNames[it] }
    return SteamGame(appId, name, tags, item?.contentDescriptorIds.orEmpty())
}
