package org.octavius.modules.games.model

import kotlinx.serialization.Serializable

/**
 * Pola jak w odpowiedzi na przeniesienie na NovelUpdates, bo tło wtyczki obsługuje obie jednakowo:
 * [saved] = false to czerwony komunikat, na który trzeba zareagować.
 */
@Serializable
data class SteamIgnoreResponse(
    val saved: Boolean,
    val message: String
)
