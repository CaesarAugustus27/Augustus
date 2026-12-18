package org.octavius.modules.games.merge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.octavius.dialog.DialogConfig
import org.octavius.dialog.GlobalDialogManager
import org.octavius.domain.game.GameStatus
import org.octavius.modules.games.localization.GamesTr

/**
 * Pyta, która z gier [games] (wiersze raportu) zostaje po scaleniu. Kliknięcie gry zamyka dialog i woła [onKept]
 * z jej id.
 */
fun showGameMergeDialog(games: List<Map<String, Any?>>, onKept: (Int) -> Unit) {
    GlobalDialogManager.show(
        DialogConfig(
            title = GamesTr.Merge.title(),
            text = GamesTr.Merge.description(),
            confirmButtonText = null,
            onDismiss = { GlobalDialogManager.dismiss() },
            content = {
                GameChoice(games) { id ->
                    GlobalDialogManager.dismiss()
                    onKept(id)
                }
            }
        )
    )
}

@Composable
private fun GameChoice(games: List<Map<String, Any?>>, onClick: (Int) -> Unit) {
    Column(
        modifier = Modifier.padding(top = 16.dp).heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        games.forEach { game ->
            OutlinedCard(onClick = { onClick(game["id"] as Int) }, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(game["game_name"] as String, style = MaterialTheme.typography.titleMedium)
                    Text(
                        listOfNotNull((game["status"] as GameStatus).toDisplayString(), game["series_name"] as String?)
                            .joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
