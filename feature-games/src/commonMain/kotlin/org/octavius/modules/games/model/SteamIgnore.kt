package org.octavius.modules.games.model

import kotlinx.serialization.Serializable

/**
 * Gra zignorowana na SteamDB albo w sklepie Steama, podsłuchana przez wtyczkę. [name] to nazwa tak, jak
 * pokazuje ją SteamDB albo sklep, razem ze znakami ™, ® i emoji - zdejmuje je aplikacja. [tags] (nazwy ze sklepu
 * po polsku) i [contentDescriptors] (numery Steama) aplikacja zamienia na kategorie; puste, gdy Steam nie
 * odpowiedział.
 */
@Serializable
data class SteamIgnore(
    val appId: Int,
    val name: String,
    val tags: List<String> = emptyList(),
    val contentDescriptors: List<Int> = emptyList()
)

/**
 * Pola jak w odpowiedzi na przeniesienie na NovelUpdates, bo tło wtyczki obsługuje obie jednakowo:
 * [saved] = false to czerwony komunikat, na który trzeba zareagować.
 */
@Serializable
data class SteamIgnoreResponse(
    val saved: Boolean,
    val message: String
)
