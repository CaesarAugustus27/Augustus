package org.octavius.modules.games.form.category

import io.github.octaviusframework.client.transaction.TransactionPlan
import io.github.octaviusframework.form.FormResultData
import io.github.octaviusframework.form.database.ConstraintError
import io.github.octaviusframework.form.database.DatabaseFormDataManager
import io.github.octaviusframework.driver.type.PgStandardType
import io.github.octaviusframework.driver.type.withPgType
import io.github.octaviusframework.form.getCurrent
import io.github.octaviusframework.form.getCurrentAs
import io.github.octaviusframework.form.getInitial
import org.octavius.modules.games.localization.GamesTr

class GameCategoryDataManager : DatabaseFormDataManager() {

    private fun loadData(loadedId: Any?) = loadData(loadedId) {
        from("games.categories", "ctg")
        map("id")
        map("name")
        map("steam/steam_content_descriptors")
        map("steam/steam_tags")
    }

    override fun initData(
        payload: Map<String, Any?>
    ): Map<String, Any?>? {
        val loadedData = loadData(payload["id"]) ?: return null
        return loadedData + payload
    }

    override fun definedFormPlans(): Map<String, (FormResultData) -> TransactionPlan> {
        return mapOf(
            "save" to { formData -> planSave(formData) }
        )
    }

    override fun constraintErrors() = mapOf(
        "categories_name_key" to ConstraintError.Field("name", GamesTr.Validation.nameExists())
    )

    private fun planSave(formResultData: FormResultData): TransactionPlan {
        val loadedId = formResultData.getInitial("id")
        // Nowa kategoria ma pola Steama puste (null)
        val descriptors = formResultData.getCurrentAs<List<Int>?>("steam/steam_content_descriptors").orEmpty()
        val tags = formResultData.getCurrentAs<List<String>?>("steam/steam_tags").orEmpty()
        val params = mapOf(
            "name" to formResultData.getCurrent("name"),
            "steam_content_descriptors" to descriptors.withPgType(PgStandardType.INT4_ARRAY),
            "steam_tags" to tags.withPgType(PgStandardType.TEXT_ARRAY)
        )
        return TransactionPlan().apply {
            if (loadedId != null) {
                update("games.categories").setValues(params).where("id = @id").asStep()
                    .executeUpdate(params + ("id" to loadedId))
            } else {
                insertInto("games.categories").values(params).asStep().executeUpdate(params)
            }
        }
    }
}
