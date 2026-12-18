package org.octavius.modules.games.form.assignseries

import io.github.octaviusframework.client.transaction.TransactionPlan
import io.github.octaviusframework.driver.type.PgStandardType
import io.github.octaviusframework.driver.type.withPgType
import io.github.octaviusframework.form.FormResultData
import io.github.octaviusframework.form.database.DatabaseFormDataManager
import io.github.octaviusframework.form.getCurrentAs

/**
 * Nadaje jedną serię wszystkim grom [gameIds].
 */
class AssignSeriesDataManager(private val gameIds: List<Int>) : DatabaseFormDataManager() {

    override fun initData(payload: Map<String, Any?>): Map<String, Any?> = payload

    override fun definedFormPlans(): Map<String, (FormResultData) -> TransactionPlan> = mapOf(
        "save" to { formData -> planSave(formData.getCurrentAs<Int>("series")) }
    )

    private fun planSave(seriesId: Int): TransactionPlan = TransactionPlan().apply {
        // Gra, która już ma tę serię, zostaje bez zmian razem z datą aktualizacji
        update("games.games")
            .setValue("series")
            .where("id = ANY(@ids) AND series IS DISTINCT FROM @series")
            .asStep().executeUpdate("series" to seriesId, "ids" to gameIds.withPgType(PgStandardType.INT4_ARRAY))
    }
}
