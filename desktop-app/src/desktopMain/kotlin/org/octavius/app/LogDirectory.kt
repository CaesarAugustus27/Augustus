package org.octavius.app

import ch.qos.logback.core.PropertyDefinerBase

/**
 * Katalog logów dla `logback.xml`. Augustus.exe pisze do `%LOCALAPPDATA%\Augustus\logs`, bo jego katalog podmienia
 * każda przebudowa. Uruchomienie z Gradle'a albo z IDE pisze do `logs` w katalogu startu.
 */
class LogDirectory : PropertyDefinerBase() {
    override fun getPropertyValue(): String =
        // Ustawia ją tylko launcher z jpackage, czyli Augustus.exe.
        if (System.getProperty("jpackage.app-path") != null) {
            System.getenv("LOCALAPPDATA").replace('\\', '/') + "/Augustus/logs"
        } else {
            "logs"
        }
}
