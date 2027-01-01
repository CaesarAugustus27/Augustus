plugins {
    alias(libs.plugins.kotlinMultiplatform)
}

/**
 * Jedno miejsce na połączenie z bazą, które widzą silniki, feature'y i aplikacja.
 *
 * Zależy tylko od klienta Octaviusa. `form-engine/core` i `ui-core` nie zależą od tego modułu, bo nie znają bazy.
 */
kotlin {
    jvm("desktop")

    sourceSets {
        val desktopMain by getting {
            dependencies {
                api(libs.octavius.client)
            }
        }
    }
}
