package org.octavius.contentscript

import org.octavius.extension.util.chrome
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
