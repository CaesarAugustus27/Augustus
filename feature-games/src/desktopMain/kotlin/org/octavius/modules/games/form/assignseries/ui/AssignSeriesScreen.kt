package org.octavius.modules.games.form.assignseries.ui

import io.github.octaviusframework.form.FormHandler
import io.github.octaviusframework.form.FormView
import org.octavius.modules.games.form.assignseries.AssignSeriesDataManager
import org.octavius.modules.games.form.assignseries.AssignSeriesSchemaBuilder
import org.octavius.modules.games.localization.GamesTr
import org.octavius.navigation.ComponentScreen
import org.octavius.navigation.Screen

class AssignSeriesScreen {
    companion object {
        /** Wybór serii dla gier [gameIds]. Po zapisie, przed powrotem, woła [onSaved]. */
        fun create(gameIds: List<Int>, onSaved: () -> Unit): Screen {
            val formHandler = FormHandler(
                formSchemaBuilder = AssignSeriesSchemaBuilder(onSaved),
                formDataManager = AssignSeriesDataManager(gameIds)
            )
            return ComponentScreen(GamesTr.AssignSeries.title(gameIds.size)) { FormView(formHandler) }
        }
    }
}
