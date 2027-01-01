package org.octavius.report.configuration

import io.github.octaviusframework.client.OctaviusClient
import io.github.octaviusframework.driver.concurrent.OctaviusDispatchers
import io.github.octaviusframework.driver.util.reflection.toDataMap
import kotlinx.coroutines.withContext
import org.octavius.database.Database

/**
 * Zapisane układy raportów z tabeli `public.report_configurations`. Układ rozpoznaje się po nazwie w obrębie raportu.
 */
object ReportConfigurationManager {
    private val db: OctaviusClient get() = Database.client

    /** Zapisuje układ albo nadpisuje ten o tej samej nazwie. Nowy domyślny zastępuje poprzedni domyślny. */
    suspend fun saveConfiguration(configuration: ReportConfiguration) {
        val flatValueMap = configuration.toDataMap("id")
        withContext(OctaviusDispatchers.Virtual) {
            db.transaction {
                if (configuration.isDefault) {
                    update("report_configurations").setExpression("is_default", "false")
                        .where("report_name = @report_name AND is_default")
                        .executeUpdate("report_name" to configuration.reportName)
                }
                insertInto("report_configurations").values(flatValueMap).onConflict {
                    onColumns("name", "report_name")
                    doUpdate(
                        "description" to "EXCLUDED.description",
                        "sort_order" to "EXCLUDED.sort_order",
                        "visible_columns" to "EXCLUDED.visible_columns",
                        "column_order" to "EXCLUDED.column_order",
                        "column_widths" to "EXCLUDED.column_widths",
                        "page_size" to "EXCLUDED.page_size",
                        "is_default" to "EXCLUDED.is_default",
                        "filters" to "EXCLUDED.filters"
                    )
                }.executeUpdate(flatValueMap)
            }
        }
    }

    suspend fun loadDefaultConfiguration(reportName: String): ReportConfiguration? =
        withContext(OctaviusDispatchers.Virtual) {
            db.select("*").from("public.report_configurations")
                .where("report_name = @report_name AND is_default = true")
                .fetchObject("report_name" to reportName)
        }

    /** Układy raportu, domyślny pierwszy, reszta po nazwie. */
    suspend fun listConfigurations(reportName: String): List<ReportConfiguration> =
        withContext(OctaviusDispatchers.Virtual) {
            db.select("*").from("public.report_configurations")
                .where("report_name = @report_name").orderBy("is_default DESC, name ASC")
                .fetchObjects("report_name" to reportName)
        }

    suspend fun deleteConfiguration(name: String, reportName: String) {
        withContext(OctaviusDispatchers.Virtual) {
            db.deleteFrom("report_configurations").where("name = @name AND report_name = @report_name")
                .executeUpdate("name" to name, "report_name" to reportName)
        }
    }
}
