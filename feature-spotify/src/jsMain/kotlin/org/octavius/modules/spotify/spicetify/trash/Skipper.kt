package org.octavius.modules.spotify.spicetify.trash

import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.await
import kotlinx.coroutines.launch
import org.octavius.modules.spotify.localization.SpotifyTr
import org.octavius.modules.spotify.spicetify.PlayerState
import org.octavius.modules.spotify.spicetify.PlayerTrack
import org.octavius.modules.spotify.spicetify.Spicetify
import org.octavius.modules.spotify.spicetify.StateUpdate
import org.octavius.modules.spotify.spicetify.artistUris
import org.octavius.modules.spotify.spicetify.key
import org.octavius.modules.spotify.spicetify.spicetifyScope
import org.octavius.modules.spotify.spicetify.textOf
import org.w3c.dom.Element
import org.w3c.dom.events.Event
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.js.Date

/**
 * Pomijanie utworów z kosza. Utwór z kosza przeskakujemy jednym skokiem do pierwszego spoza kosza wśród następnych
 * w stanie odtwarzacza. Stan przychodzi razem z `songchange`, więc decyzja zapada od razu (poza świeżo puszczonym
 * kontekstem, patrz [stateToDecide]):
 * - w następnych utwór spoza kosza: skok na niego;
 * - same utwory z kosza (stan ma ich najwyżej 50): skok na ostatni i dalej przy jego `songchange`;
 * - brak następnych: bez powtarzania to koniec, więc pauza; z powtarzaniem `next()`, które zawija na początek;
 * - utwór już minięty w tym ciągu skoków to pełne okrążenie, więc też pauza.
 */
object Skipper {
    private const val CONTEXT_LOAD_WAIT_MS = 3000
    private const val BACK_WINDOW_MS = 3000
    private const val SKIP_BACK_SELECTOR = "[data-testid='control-button-skip-back'], .main-skipBackButton-button"
    private val CONTEXT_END = setOf("spotify:delimiter", "spotify:meta:delimiter")

    /** Numer zmiany; skok liczony na starym stanie nie może przebić nowszej zmiany utworu. */
    private var skipRun = 0

    /** Utwory z kosza minięte od ostatniego utworu spoza kosza. */
    private val passed = mutableSetOf<String>()
    private var passedContext: String? = null
    private var backPressedAt = 0.0

    /** Nasłuch na całym dokumencie, bo Spotify potrafi przerenderować pasek odtwarzacza razem z przyciskiem. */
    fun listenForBack() {
        document.addEventListener("click", { event: Event ->
            if ((event.target as? Element)?.closest(SKIP_BACK_SELECTOR) != null) backPressedAt = Date.now()
        }, true)
    }

    fun onSongChange() {
        val context = Spicetify.Player.data?.context?.uri
        val newContext = context != passedContext
        if (newContext) {
            passed.clear()
            passedContext = context
        }

        // Powrót przyciskiem „Poprzedni” do utworu z kosza: użytkownik chce go posłuchać. Kliknięcie jest ważne przez
        // BACK_WINDOW_MS i tylko dla najbliższej zmiany utworu, więc cofnięcie na początek tego samego utworu nie
        // wyłącza pomijania na później.
        val wentBack = Date.now() - backPressedAt < BACK_WINDOW_MS
        backPressedAt = 0.0

        val item = Spicetify.Player.data?.item
        if (wentBack || item == null || !TrashStore.isTrashed(item)) {
            skipRun++
            passed.clear()
            return
        }
        spicetifyScope.launch { skipTrashed(item, newContext) }
    }

    /** Przeskakuje grający utwór, jeśli to [uri] albo utwór wykonawcy [uri]. */
    fun skipIfPlaying(uri: String) {
        val item = Spicetify.Player.data?.item ?: return
        if (item.uri == uri || uri in item.artistUris()) spicetifyScope.launch { skipTrashed(item, false) }
    }

    private suspend fun skipTrashed(item: PlayerTrack, newContext: Boolean) {
        val run = ++skipRun
        if (!passed.add(item.key())) return stopPlayback()

        val state = stateToDecide(item, newContext) ?: return
        if (run != skipRun) return

        val upcoming = upcomingOf(state)
        val target = upcoming.firstOrNull { !TrashStore.isTrashed(it) }
        if (target != null) return skipTo(target)
        if (upcoming.isEmpty()) return if (Spicetify.Player.getRepeat() == 0) stopPlayback() else Spicetify.Player.next()

        // Ostatniego nie oznaczamy, bo na nim wylądujemy
        upcoming.dropLast(1).forEach { passed.add(it.key()) }
        skipTo(upcoming.last())
    }

    private suspend fun skipTo(track: PlayerTrack) {
        Spicetify.Player.origin.skipTo(track).await()
    }

    /**
     * Stan odtwarzacza z grającym [item], na którym można oprzeć decyzję; `null`, jeśli gra już co innego.
     *
     * Świeżo puszczony kontekst klient najpierw pokazuje skrótem: najwyżej trzy następne i żadnego poprzedniego. Skrót
     * jest początkiem pełnej listy, więc skok liczony na nim jest dobry, ale brak następnych w skrócie nie przesądza o
     * końcu. Wtedy czekamy na zdarzenie `update` z wczytanym kontekstem. Kontekst, w którym nie ma nic przed [item] ani
     * za nim, takiego zdarzenia nie dostanie, więc koniec potwierdza dopiero [CONTEXT_LOAD_WAIT_MS].
     */
    private suspend fun stateToDecide(item: PlayerTrack, newContext: Boolean): PlayerState? {
        fun playing(state: PlayerState?) = state?.takeIf { it.item?.key() == item.key() }

        val state = playing(Spicetify.Player.data) ?: return null
        if (!newContext || !mayBePreview(state)) return state

        val events = Spicetify.Player.origin.getEvents()
        return suspendCoroutine { continuation ->
            var finished = false
            var timeout = 0
            lateinit var onUpdate: (StateUpdate) -> Unit
            fun check(current: PlayerState?, final: Boolean) {
                if (finished) return
                val now = playing(current)
                if (now != null && !final && mayBePreview(now)) return
                finished = true
                window.clearTimeout(timeout)
                events.removeListener("update", onUpdate)
                continuation.resume(now)
            }
            onUpdate = { event -> check(event.data, false) }
            timeout = window.setTimeout({ check(Spicetify.Player.data, true) }, CONTEXT_LOAD_WAIT_MS)
            events.addListener("update", onUpdate)
        }
    }

    /** Stan bez poprzednich i następnych utworów może być jeszcze skrótem świeżego kontekstu. */
    private fun mayBePreview(state: PlayerState) = state.previousItems.isEmpty() && upcomingOf(state).isEmpty()

    /**
     * Następne utwory tak, jak pokazuje je kolejka klienta: do końca kontekstu (dalej jest autoplay), bez wpisów
     * technicznych, ukrytych i niedostępnych.
     */
    private fun upcomingOf(state: PlayerState): List<PlayerTrack> =
        state.nextItems.asSequence()
            .takeWhile { it.uri !in CONTEXT_END }
            .filter {
                !it.uri.startsWith("spotify:meta:") && textOf(it.metadata?.hidden) != "true" &&
                    textOf(it.metadata?.availability_restrictions) == null
            }
            .toList()

    private fun stopPlayback() {
        passed.clear()
        Spicetify.Player.pause()
        Spicetify.showNotification(SpotifyTr.Trash.onlyTrashLeft())
    }
}
