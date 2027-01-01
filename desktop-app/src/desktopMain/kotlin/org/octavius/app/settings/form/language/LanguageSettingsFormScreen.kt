package org.octavius.app.settings.form.language

import org.octavius.app.localization.AppTr
import io.github.octaviusframework.form.FormHandler
import io.github.octaviusframework.form.FormView
import org.octavius.navigation.ComponentScreen
import org.octavius.navigation.Screen

class LanguageSettingsFormScreen {
    companion object {
        fun create(): Screen {
            val title = AppTr.Settings.Language.title()
            val formHandler = FormHandler(
                formSchemaBuilder = LanguageSettingsSchemaBuilder(),
                formDataManager = LanguageSettingsDataManager()
            )
            return ComponentScreen(title) { FormView(formHandler) }
        }
    }
}
