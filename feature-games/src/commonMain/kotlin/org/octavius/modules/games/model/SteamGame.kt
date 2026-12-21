package org.octavius.modules.games.model

import kotlinx.serialization.Serializable
import org.octavius.domain.game.GameStatus

/**
 * Gra ze Steama: zignorowana na SteamDB albo w sklepie, podsłuchana przez wtyczkę, albo ze strony gry otwartej w
 * popupie. [name] to nazwa tak, jak pokazuje ją SteamDB albo sklep, razem ze znakami ™, ® i emoji - zdejmuje je
 * aplikacja. [tags] (nazwy ze sklepu po polsku) i [contentDescriptors] (numery Steama) aplikacja zamienia na
 * kategorie; puste, gdy Steam nie odpowiedział.
 */
@Serializable
data class SteamGame(
    val appId: Int,
    val name: String,
    val tags: List<String> = emptyList(),
    val contentDescriptors: List<Int> = emptyList()
)

/** Gra z bazy, którą popup pokazuje przy grze ze Steama. */
@Serializable
data class SteamGameMatch(
    val gameId: Int,
    val name: String,
    val status: GameStatus
)

/**
 * Co jest w bazie dla gry ze Steama: [linked], gdy appid jest już podpięty, a bez niego [candidates], gry o tej
 * samej nazwie albo, gdy takiej nie ma, o tej samej nazwie bez dopisku wydania. [error] to błąd bazy.
 */
@Serializable
data class SteamGameCheckResponse(
    val linked: SteamGameMatch? = null,
    val candidates: List<SteamGameMatch> = emptyList(),
    val error: String? = null
)

/** Podpięcie appid do gry [gameId] wybranej w popupie, bez zmiany jej statusu. Otwiera ją w formularzu. */
@Serializable
data class SteamLinkRequest(
    val appId: Int,
    val gameId: Int
)

@Serializable
data class SteamLinkResponse(
    val success: Boolean,
    val message: String
)

/** Otwarcie gry [gameId] w formularzu aplikacji. */
@Serializable
data class GameOpenRequest(
    val gameId: Int
)
