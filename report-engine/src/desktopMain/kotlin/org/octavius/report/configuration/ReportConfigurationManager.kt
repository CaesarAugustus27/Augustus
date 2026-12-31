package org.octavius.report.configuration

import io.github.octaviusframework.client.DataResult
import io.github.octaviusframework.client.OctaviusClient
import io.github.octaviusframework.client.dbResult
import io.github.octaviusframework.driver.util.reflection.toDataMap
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.octavius.dialog.ErrorDialogConfig
import org.octavius.dialog.GlobalDialogManager

class ReportConfigurationManager : KoinComponent {

    val db: OctaviusClient by inject()
    fun saveConfiguration(configuration: ReportConfiguration): Boolean {
        val flatValueMap = configuration.toDataMap("id")
        val result = dbResult {
            db.insertInto("report_configurations").values(flatValueMap).onConflict {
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

        return when (result) {
            is DataResult.Failure -> {
                GlobalDialogManager.show(ErrorDialogConfig(result.error))
                false
            }

            is DataResult.Success<Long> -> true
        }
    }

    fun loadDefaultConfiguration(reportName: String): ReportConfiguration? {
        val result: DataResult<ReportConfiguration?> = dbResult {
            db.select("*").from("public.report_configurations")
                .where("report_name = @report_name AND is_default = true")
                .fetchObject("report_name" to reportName)
        }

        return when (result) {
            is DataResult.Failure -> {
                GlobalDialogManager.show(ErrorDialogConfig(result.error))
                null
            }

            is DataResult.Success<ReportConfiguration?> -> result.value
        }
    }

    fun listConfigurations(reportName: String): List<ReportConfiguration> {
        val result: DataResult<List<ReportConfiguration>> = dbResult {
            db.select("*").from("public.report_configurations")
                .where("report_name = @report_name").orderBy("is_default DESC, name ASC")
                .fetchObjects("report_name" to reportName)
        }

        return when (result) {
            is DataResult.Failure -> {
                GlobalDialogManager.show(ErrorDialogConfig(result.error))
                emptyList()
            }

            is DataResult.Success<List<ReportConfiguration>> -> result.value
        }
    }

    fun deleteConfiguration(name: String, reportName: String): Boolean {

        val result = dbResult {
            db.deleteFrom("report_configurations").where("name = @name AND report_name = @report_name")
                .executeUpdate("name" to name, "report_name" to reportName)
        }

        return when (result) {
            is DataResult.Failure -> {
                GlobalDialogManager.show(ErrorDialogConfig(result.error))
                false
            }

            is DataResult.Success -> {
                result.value > 0
            }
        }
    }
}
