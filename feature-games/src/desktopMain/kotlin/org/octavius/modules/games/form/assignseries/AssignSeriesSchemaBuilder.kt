package org.octavius.modules.games.form.assignseries

import io.github.octaviusframework.client.query.QueryFragment
import io.github.octaviusframework.form.FormSchemaBuilder
import io.github.octaviusframework.form.control.Control
import io.github.octaviusframework.form.control.ControlAction
import io.github.octaviusframework.form.control.button.ButtonControl
import io.github.octaviusframework.form.control.button.ButtonType
import io.github.octaviusframework.form.database.DatabaseControl
import org.octavius.localization.Tr
import org.octavius.modules.games.localization.GamesTr
import org.octavius.navigation.AppRouter

class AssignSeriesSchemaBuilder(private val onSaved: () -> Unit) : FormSchemaBuilder() {

    override fun defineContentOrder(): List<String> = listOf("series")
    override fun defineActionBarOrder(): List<String> = listOf("cancel_button", "save_button")

    override fun defineControls(): Map<String, Control<*>> = mapOf(
        "series" to DatabaseControl(
            label = GamesTr.AssignSeries.series(),
            query = QueryFragment("SELECT id, name FROM games.series"),
            displayColumn = "name",
            required = true
        ),
        "save_button" to ButtonControl(
            text = Tr.Action.save(),
            buttonType = ButtonType.Filled,
            actions = listOf(
                ControlAction {
                    if (trigger.triggerAction("save", true)) {
                        onSaved()
                        AppRouter.goBack()
                    }
                }
            )
        ),
        "cancel_button" to ButtonControl(
            text = Tr.Action.cancel(),
            buttonType = ButtonType.Outlined,
            actions = listOf(
                ControlAction {
                    AppRouter.goBack()
                }
            )
        )
    )
}
