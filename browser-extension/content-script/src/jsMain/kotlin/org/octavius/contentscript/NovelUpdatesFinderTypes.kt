package org.octavius.contentscript

import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.async
import kotlinx.coroutines.await
import org.octavius.domain.asian.PublicationType
import org.octavius.modules.asian.parser.NovelUpdatesParser
import org.w3c.dom.Document
import org.w3c.dom.parsing.DOMParser

// Przy gęstych datach okno strony zajmuje w zapytaniu o typ więcej niż jedną stronę wyników; dalej
// lepiej nie zgadywać niż pytać NovelUpdates bez końca.
private const val MAX_PAGES_PER_TYPE = 4

/**
 * Typy serii na bieżącej stronie series findera, po sid; serii bez typu w mapie nie ma.
 *
 * Wiersz wyniku typu nie pokazuje. Przy wczytaniu strony idą więc dwa zapytania z jej własnymi
 * filtrami, zawężone do light i do published novel oraz do dat ostatniego wydania z tej strony. Wiersz,
 * który się w nich znajdzie, ma ten typ, a reszta to web novel. Zapytania idą od razu, a nie przy
 * pierwszym przeniesieniu, bo przeniesiona seria wypada z wyników filtra „bez list”.
 *
 * Seria bez wydań (N/A) nie ma daty, po której dałoby się ją znaleźć, a nieudane zapytanie nie mówi nic
 * o żadnym wierszu - takie serie zostają bez typu.
 */
@OptIn(DelicateCoroutinesApi::class)
fun novelUpdatesFinderTypes(): Deferred<Map<String, PublicationType>> =
    if (NovelUpdatesParser.isFinderPage(window.location.href)) GlobalScope.async { loadFinderTypes() }
    else CompletableDeferred(emptyMap())

private suspend fun loadFinderTypes(): Map<String, PublicationType> {
    val rows = NovelUpdatesParser.finderRows(document).filter { it.lastRelease != null }
    if (rows.isEmpty()) return emptyMap()
    val from = rows.minOf { it.lastRelease!! }
    val to = rows.maxOf { it.lastRelease!! }

    val found = mutableMapOf<String, PublicationType>()
    for (type in listOf(PublicationType.LightNovel, PublicationType.PublishedNovel)) {
        val sids = sidsOfType(type, from, to)
        if (sids == null) {
            console.warn("[Augustus] nie ustaliłem typów serii na tej stronie findera - przeniesione dostaną Web Novel")
            return emptyMap()
        }
        sids.forEach { found[it] = type }
    }

    val types = rows.associate { it.sid to (found[it.sid] ?: PublicationType.WebNovel) }
    console.log("[Augustus] typy na stronie findera:", types.values.groupingBy { it.name }.eachCount().toString())
    return types
}

/** Sidy serii typu [type] wydanych ostatnio między [from] a [to]; `null`, gdy nie da się ich ustalić. */
private suspend fun sidsOfType(type: PublicationType, from: String, to: String): Set<String>? {
    val sids = mutableSetOf<String>()
    for (page in 1..MAX_PAGES_PER_TYPE) {
        val response = fetchDocument(NovelUpdatesParser.finderTypeQuery(type, from, page)) ?: return null
        val rows = NovelUpdatesParser.finderResults(response) ?: return null
        rows.mapTo(sids) { it.sid }
        // Wyniki idą rosnąco po dacie, więc wiersz późniejszy niż okno zamyka wszystko, co w nie trafia.
        if (rows.size < NovelUpdatesParser.FINDER_PAGE_SIZE || rows.any { (it.lastRelease ?: "") > to }) return sids
    }
    return null
}

private suspend fun fetchDocument(url: String): Document? {
    val response = try {
        window.fetch(url).await()
    } catch (e: Throwable) {
        return null
    }
    if (!response.ok) return null
    return DOMParser().parseFromString(response.text().await(), "text/html")
}
