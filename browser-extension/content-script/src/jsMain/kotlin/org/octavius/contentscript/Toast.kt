package org.octavius.contentscript

import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.HTMLElement

private const val CONTAINER_ID = "augustus-toasts"

/**
 * Komunikat w lewym górnym rogu strony, bez przechodzenia do popupu. Przy wywalaniu całej strony do kosza
 * przychodzi ich kilkadziesiąt naraz, więc układają się jeden pod drugim, od najnowszego. Leżą na menu strony,
 * więc przepuszczają kliknięcia. Te o niezapisanych przeniesieniach i ostrzeżenia ([warning]: zapisane, ale coś
 * trzeba sprawdzić) wiszą dłużej, bo to na nie trzeba zareagować.
 */
fun showToast(text: String, saved: Boolean, warning: Boolean = false) {
    val container = document.getElementById(CONTAINER_ID) as? HTMLElement
        ?: (document.createElement("div") as HTMLElement).also {
            it.id = CONTAINER_ID
            it.style.cssText = "position:fixed;left:16px;top:16px;z-index:2147483647;pointer-events:none;" +
                "display:flex;flex-direction:column;gap:6px;max-width:420px"
            document.body?.appendChild(it)
        }

    val toast = document.createElement("div") as HTMLElement
    toast.textContent = "Augustus: $text"
    toast.style.cssText = "padding:8px 12px;border-radius:6px;font:13px/1.4 sans-serif;color:#fff;" +
        "box-shadow:0 2px 6px rgba(0,0,0,.3);background:" + when {
            !saved -> "#c62828"
            warning -> "#b26a00"
            else -> "#2e7d32"
        }
    container.prepend(toast)

    window.setTimeout({ toast.remove() }, if (saved && !warning) 3000 else 10000)
}
