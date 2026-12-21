package org.octavius.extension.games

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.octavius.extension.app.ActionButton
import org.octavius.extension.app.InfoRow
import org.octavius.extension.app.StatusCard
import org.octavius.extension.app.StatusMessage
import org.octavius.extension.localization.PopupTr
import org.octavius.modules.games.model.GameOpenRequest
import org.octavius.modules.games.model.SteamGameCheckResponse
import org.octavius.modules.games.model.SteamGameMatch
import org.octavius.modules.games.model.SteamLinkRequest
import org.octavius.modules.games.parser.SteamGamePageData
import org.octavius.navigation.Screen

/**
 * Gra ze strony sklepu Steama albo SteamDB i to, co o niej wie baza. Gra z podpiętym appid otwiera się w aplikacji.
 * Bez niego popup pokazuje gry pasujące nazwą i do każdej da się podpiąć appid, bez zmiany jej statusu, albo dodaje
 * grę jako nową. Podpięta i dodana gra otwiera się w formularzu, jak przy mangach.
 */
class SteamGameScreen(private val data: SteamGamePageData) : Screen {
    override val title = "steamGameScreen"

    @Composable
    override fun Content() {
        var isLoading by remember { mutableStateOf(false) }
        var checked by remember { mutableStateOf(false) }
        var checkResponse by remember { mutableStateOf<SteamGameCheckResponse?>(null) }
        var statusMessage by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
        val coroutineScope = rememberCoroutineScope()

        suspend fun check() {
            checkResponse = ApiClient.checkSteamGame(data.game)
            checked = true
        }

        LaunchedEffect(data) { check() }

        // Po udanym podpięciu albo dodaniu sprawdzamy jeszcze raz, więc ekran pokazuje już grę z appid i jej otwarcie.
        fun runAction(action: suspend () -> Pair<String, Boolean>) {
            isLoading = true
            statusMessage = null
            coroutineScope.launch {
                val result = action()
                if (result.second) check()
                statusMessage = result
                isLoading = false
            }
        }

        val addAsNew: suspend () -> Pair<String, Boolean> = {
            val response = ApiClient.addSteamGame(data.game)
            Pair(response.message, response.success)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                PopupTr.Common.header(),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            )
            Text(
                PopupTr.Common.source(data.source),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            val check = checkResponse
            val linked = check?.linked
            val error = check?.error
            when {
                !checked -> {}
                check == null -> StatusMessage(PopupTr.Common.noConnection(), false)
                error != null -> StatusMessage(error, false)
                linked != null -> StatusCard(
                    icon = Icons.Default.CheckCircle,
                    heading = PopupTr.Common.alreadyInDatabase(),
                    lines = listOf(describe(linked)),
                    container = MaterialTheme.colorScheme.primaryContainer,
                    content = MaterialTheme.colorScheme.onPrimaryContainer
                )
                check.candidates.isNotEmpty() -> StatusCard(
                    icon = Icons.Default.Warning,
                    heading = PopupTr.Games.similarGame(),
                    lines = check.candidates.map(::describe),
                    container = MaterialTheme.colorScheme.tertiaryContainer,
                    content = MaterialTheme.colorScheme.onTertiaryContainer
                )
                else -> StatusMessage(PopupTr.Games.notInDatabase(), false)
            }
            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState())) {
                    InfoRow(PopupTr.Games.name(), data.game.name)
                    InfoRow(PopupTr.Games.appId(), data.game.appId.toString())
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            when {
                !checked -> ActionButton(PopupTr.Common.checking(), enabled = false, isLoading = true) {}

                linked != null -> ActionButton(PopupTr.Common.openInAugustus(), !isLoading, isLoading) {
                    runAction {
                        if (ApiClient.openGame(GameOpenRequest(linked.gameId))) Pair(PopupTr.Common.opened(), true)
                        else Pair(PopupTr.Common.noConnection(), false)
                    }
                }

                check == null || check.error != null -> {}

                check.candidates.isEmpty() -> ActionButton(PopupTr.Common.addToAugustus(), !isLoading, isLoading) {
                    runAction(addAsNew)
                }

                else -> {
                    check.candidates.forEach { candidate ->
                        ActionButton(PopupTr.Common.linkTo(candidate.name), !isLoading, isLoading) {
                            runAction {
                                val response = ApiClient.linkSteamGame(SteamLinkRequest(data.game.appId, candidate.gameId))
                                Pair(response.message, response.success)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    OutlinedButton(
                        onClick = { runAction(addAsNew) },
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(PopupTr.Games.addAsNew())
                    }
                }
            }

            statusMessage?.let { (message, isSuccess) -> StatusMessage(message, isSuccess) }
        }
    }

    private fun describe(game: SteamGameMatch): String = PopupTr.Games.game(game.name, game.status.toDisplayString())
}
