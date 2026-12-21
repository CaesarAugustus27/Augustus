package org.octavius.extension.games

import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import org.octavius.extension.app.AUGUSTUS_URL
import org.octavius.extension.app.augustusClient
import org.octavius.extension.localization.PopupTr
import org.octavius.modules.games.model.GameOpenRequest
import org.octavius.modules.games.model.SteamGame
import org.octavius.modules.games.model.SteamGameCheckResponse
import org.octavius.modules.games.model.SteamLinkRequest
import org.octavius.modules.games.model.SteamLinkResponse

/** Trasy gier w API Augustusa. */
object ApiClient {

    /** `null`, gdy Augustus nie odpowiedział. */
    suspend fun checkSteamGame(request: SteamGame): SteamGameCheckResponse? =
        try {
            augustusClient.post("$AUGUSTUS_URL/api/games/steam/check") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.body()
        } catch (e: Exception) {
            println("Błąd API (/steam/check): ${e.message}")
            null
        }

    suspend fun linkSteamGame(request: SteamLinkRequest): SteamLinkResponse =
        try {
            augustusClient.post("$AUGUSTUS_URL/api/games/steam/link") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.body()
        } catch (e: Exception) {
            println("Błąd API (/steam/link): ${e.message}")
            SteamLinkResponse(success = false, message = PopupTr.Common.noConnection())
        }

    suspend fun addSteamGame(request: SteamGame): SteamLinkResponse =
        try {
            augustusClient.post("$AUGUSTUS_URL/api/games/steam/add") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.body()
        } catch (e: Exception) {
            println("Błąd API (/steam/add): ${e.message}")
            SteamLinkResponse(success = false, message = PopupTr.Common.noConnection())
        }

    suspend fun openGame(request: GameOpenRequest): Boolean =
        try {
            augustusClient.post("$AUGUSTUS_URL/api/games/open") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.status.isSuccess()
        } catch (e: Exception) {
            println("Błąd API (/open): ${e.message}")
            false
        }
}
