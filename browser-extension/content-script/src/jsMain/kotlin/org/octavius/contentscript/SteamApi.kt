package org.octavius.contentscript

import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.async
import org.octavius.extension.util.chrome
import org.octavius.modules.games.parser.SteamStore
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * Treść odpowiedzi API Steama spod [url] albo `null`, gdy zapytanie się nie udało. Zapytanie wysyła tło
 * wtyczki, bo content script podlega CORS strony.
 */
suspend fun fetchSteamApi(url: String): String? = suspendCoroutine { continuation ->
    val message: dynamic = js("({})")
    message.action = "fetchSteamApi"
    message.url = url
    chrome.runtime.sendMessage(message) { response ->
        chrome.runtime.lastError
        continuation.resume(response as? String)
    }
}

/** Nazwy tagów sklepu po numerze, pobrane raz na stronę; pusta mapa, gdy Steam nie odpowiedział. */
@OptIn(DelicateCoroutinesApi::class)
val steamTagNames by lazy {
    GlobalScope.async { fetchSteamApi(SteamStore.tagListUrl())?.let(SteamStore::parseTagNames).orEmpty() }
}
