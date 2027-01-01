package org.octavius.database

import io.github.octaviusframework.client.OctaviusClient

/**
 * Połączenie aplikacji z bazą. [client] ustawia start aplikacji, zanim pokaże główne okno, a testy podstawiają mocka.
 */
object Database {
    lateinit var client: OctaviusClient

    /** Zamyka połączenie, jeśli zdążyło powstać. */
    fun close() {
        if (::client.isInitialized) client.close()
    }
}
