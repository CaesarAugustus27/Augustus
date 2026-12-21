package org.octavius.extension.asian

import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import org.octavius.extension.app.AUGUSTUS_URL
import org.octavius.extension.app.augustusClient
import org.octavius.extension.localization.PopupTr
import org.octavius.modules.asian.model.PublicationAddRequest
import org.octavius.modules.asian.model.PublicationAddResponse
import org.octavius.modules.asian.model.PublicationCheckRequest
import org.octavius.modules.asian.model.PublicationCheckResponse
import org.octavius.modules.asian.model.PublicationLinkRequest
import org.octavius.modules.asian.model.PublicationLinkResponse
import org.octavius.modules.asian.model.TitleOpenRequest

object ApiClient {

    suspend fun addPublication(request: PublicationAddRequest): PublicationAddResponse {
        return try {
            augustusClient.post("$AUGUSTUS_URL/api/asian-media/add") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.body()
        } catch (e: Exception) {
            println("Błąd API: ${e.message}")
            PublicationAddResponse(success = false, message = PopupTr.Common.noConnection())
        }
    }

    suspend fun checkPublicationExistence(request: PublicationCheckRequest): PublicationCheckResponse {
        return try {
            augustusClient.post("$AUGUSTUS_URL/api/asian-media/check") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.body()
        } catch (e: Exception) {
            println("Błąd API (/check): ${e.message}")
            PublicationCheckResponse(found = false)
        }
    }

    suspend fun linkPublication(request: PublicationLinkRequest): PublicationLinkResponse {
        return try {
            augustusClient.post("$AUGUSTUS_URL/api/asian-media/link") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.body()
        } catch (e: Exception) {
            println("Błąd API (/link): ${e.message}")
            PublicationLinkResponse(success = false, message = PopupTr.Common.noConnection())
        }
    }

    suspend fun openTitle(request: TitleOpenRequest): Boolean {
        return try {
            augustusClient.post("$AUGUSTUS_URL/api/asian-media/open") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.status.isSuccess()
        } catch (e: Exception) {
            println("Błąd API (/open): ${e.message}")
            false
        }
    }
}
