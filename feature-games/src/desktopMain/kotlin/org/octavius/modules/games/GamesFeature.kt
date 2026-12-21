package org.octavius.modules.games

import org.octavius.contract.ApiModule
import org.octavius.contract.FeatureModule
import org.octavius.contract.ScreenFactory
import org.octavius.modules.games.api.GamesApi
import org.octavius.modules.games.form.game.ui.GameFormScreen
import org.octavius.modules.games.navigation.GameTab
import org.octavius.navigation.Screen
import org.octavius.navigation.Tab

object GamesFeature : FeatureModule {

    const val TAB_ID = "games"
    const val GAME_FORM_SCREEN_ID = "gameForm"

    override val name: String = "games"
    override val order: Int = 20
    override val schema: String = "games"
    override fun getTab(): Tab = GameTab()
    override fun getApiModules(): List<ApiModule> = listOf(GamesApi())
    override fun getScreenFactories(): List<ScreenFactory> = listOf(
        object : ScreenFactory {
            override val screenId: String = GAME_FORM_SCREEN_ID

            override fun create(payload: Map<String, Any>?): Screen {
                val entityId = payload?.get("entityId") as? Int
                require(entityId != null) { "Payload musi zawierać 'entityId' dla tego ekranu." }
                return GameFormScreen.create(entityId = entityId)
            }
        }
    )
}
