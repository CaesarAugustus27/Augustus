package org.octavius.app

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.github.octaviusframework.client.OctaviusClient
import io.github.octaviusframework.client.scanner.registerAnnotatedTypes
import io.github.octaviusframework.driver.exception.findOctaviusCause
import io.github.octaviusframework.driver.jdbc.OctaviusDataSource
import org.octavius.app.settings.domain.DatabaseSettings
import javax.sql.DataSource
import kotlin.time.Duration.Companion.seconds

/**
 * Łączy się z bazą, migruje ją i oddaje klienta gotowego do pracy.
 *
 * Kolejność jest tu istotna: migracje idą przed zbudowaniem klienta, bo to one tworzą typy
 * (enumy, kompozyty), a katalog typów sterownik czyta raz na bazę. Migrator przeładowuje go na koniec
 * każdego przebiegu, więc rejestracja typów widzi już wszystko, co migracje utworzyły.
 *
 * @param settings Adres i dane logowania.
 * @param featureSchemas Schematy znalezionych featurów, w ich kolejności. Razem z `public` trafiają do
 * `search_path` każdego połączenia i każdy z nich migruje się osobno (patrz [migrateDatabase]).
 */
fun connectToDatabase(settings: DatabaseSettings, featureSchemas: List<String>): OctaviusClient {
    val dataSource: DataSource
    try {
        val octavius = OctaviusDataSource().apply {
            url = settings.url
            user = settings.username
            password = settings.password
            logParameterValues = true
            setProperty("search_path", (listOf(PUBLIC_SCHEMA) + featureSchemas).joinToString(","))
        }
        dataSource = HikariDataSource(HikariConfig().apply {
            this.dataSource = octavius
            poolName = "octavius-app"
            // Aplikacja ma jednego użytkownika, więc w spoczynku wystarcza jedno połączenie. Kolejne pula
            // otwiera przy równoległych zapytaniach (najwyżej 10) i zamyka po 10 minutach bezczynności.
            minimumIdle = 1
            // Tyle czeka zarówno pożyczenie połączenia z puli, jak i handshake nowego (Hikari przekazuje
            // to sterownikowi jako loginTimeout). Lokalna baza odpowiada w milisekundach, więc limit
            // dotyczy w praktyce tylko wyłączonego serwera albo złego adresu w ustawieniach: wtedy dialog
            // błędu pojawia się po 5 s.
            connectionTimeout = 5.seconds.inWholeMilliseconds
        })
    } catch (e: Exception) {
        throw e.findOctaviusCause() ?: e
    }

    // Cokolwiek pójdzie nie tak przed oddaniem klienta, pula zostaje bez właściciela - a ekran
    // błędu bazy pozwala spróbować ponownie, więc nieodebrana pula zostawałaby przy każdej próbie.
    try {
        migrateDatabase(dataSource, featureSchemas)

        return OctaviusClient.fromDataSource(dataSource, ownsDataSource = true).apply {
            execute {
                typeManager.registerParameterConverter(CleanStringParameterConverter)
                typeManager.registerResultConverter(PgIntervalAsDurationConverter)
                typeManager.registerParameterConverter(DurationAsPgIntervalConverter)
            }

            registerAnnotatedTypes("org.octavius")
        }
    } catch (e: Throwable) {
        dataSource.close()
        throw e
    }
}
