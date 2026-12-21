package org.octavius.extension.app

import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json

/** Adres wbudowanego serwera Augustusa. */
const val AUGUSTUS_URL = "http://localhost:8080"

/** Klient HTTP do API Augustusa, wspólny dla ekranów popupu. */
val augustusClient = HttpClient {
    install(ContentNegotiation) {
        json(Json {
            ignoreUnknownKeys = true
            isLenient = true
        })
    }
}
