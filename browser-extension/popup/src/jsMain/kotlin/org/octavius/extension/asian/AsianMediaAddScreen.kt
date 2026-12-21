package org.octavius.extension.asian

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
import org.octavius.modules.asian.model.AsianPublicationData
import org.octavius.modules.asian.model.PublicationAddRequest
import org.octavius.modules.asian.model.PublicationCheckRequest
import org.octavius.modules.asian.model.PublicationCheckResponse
import org.octavius.modules.asian.model.PublicationLinkRequest
import org.octavius.modules.asian.model.TitleOpenRequest
import org.octavius.navigation.Screen

/**
 * Ekran dedykowany do wyświetlania danych sparsowanych ze strony i umożliwiający dodanie ich do bazy
 * danych Augustus - albo podpięcie do tytułu, który już tam jest.
 *
 * Co da się zrobić, zależy od tego, co znalazł `/check`: seria rozpoznana po identyfikatorze już jest
 * w bazie i można ją tylko otworzyć; podobny tytuł to podpowiedź, że może chodzi o istniejący tytuł;
 * brak dopasowania - zwykłe dodanie.
 */
class AsianMediaAddScreen(private val data: AsianPublicationData) : Screen {
    override val title = "asianMediaAddScreen"

    @Composable
    override fun Content() {
        var isLoading by remember { mutableStateOf(false) }
        var checkResponse by remember { mutableStateOf<PublicationCheckResponse?>(null) }
        var statusMessage by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
        val coroutineScope = rememberCoroutineScope()

        suspend fun check() = ApiClient.checkPublicationExistence(PublicationCheckRequest(data.titles, data.externalId))

        // Sprawdź przy wejściu na ekran, czy seria już jest w bazie
        LaunchedEffect(data) {
            checkResponse = check()
        }

        // Po udanym dodaniu albo podpięciu sprawdzamy jeszcze raz: seria jest już w bazie po
        // identyfikatorze, więc ekran przestaje proponować dodanie jej drugi raz.
        fun runAction(action: suspend () -> Pair<String, Boolean>) {
            isLoading = true
            statusMessage = null
            coroutineScope.launch {
                val result = action()
                if (result.second) checkResponse = check()
                statusMessage = result
                isLoading = false
            }
        }

        val addAsNew: suspend () -> Pair<String, Boolean> = {
            val response = ApiClient.addPublication(
                PublicationAddRequest(
                    titles = data.titles,
                    type = data.type,
                    language = data.language,
                    externalId = data.externalId
                )
            )
            Pair(response.message, response.success)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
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

            // Co już jest w bazie
            val check = checkResponse
            if (check != null && check.found) {
                if (check.byExternalId) {
                    StatusCard(
                        icon = Icons.Default.CheckCircle,
                        heading = PopupTr.Common.alreadyInDatabase(),
                        lines = foundLines(check),
                        container = MaterialTheme.colorScheme.primaryContainer,
                        content = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                } else {
                    StatusCard(
                        icon = Icons.Default.Warning,
                        heading = PopupTr.AsianMedia.similarTitleInDatabase(),
                        lines = foundLines(check),
                        container = MaterialTheme.colorScheme.tertiaryContainer,
                        content = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Main Content Card
            Card(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        PopupTr.AsianMedia.detectedTitles(),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )

                    if (data.titles.isEmpty()) {
                        Text(PopupTr.AsianMedia.noTitles(), style = MaterialTheme.typography.bodyMedium)
                    } else {
                        data.titles.forEach { title ->
                            Text(
                                "• $title",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(vertical = 2.dp, horizontal = 4.dp)
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), thickness = 0.5.dp)

                    InfoRow(PopupTr.AsianMedia.type(), data.type.toDisplayString())
                    InfoRow(PopupTr.AsianMedia.language(), data.language.toDisplayString())
                    InfoRow(PopupTr.AsianMedia.identifier(), data.externalId?.id ?: PopupTr.AsianMedia.noIdentifier())
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Action Buttons
            val titleId = check?.titleId
            when {
                check == null -> ActionButton(PopupTr.Common.checking(), enabled = false, isLoading = true) {}

                check.byExternalId && titleId != null -> ActionButton(PopupTr.Common.openInAugustus(), !isLoading, isLoading) {
                    runAction {
                        if (ApiClient.openTitle(TitleOpenRequest(titleId))) Pair(PopupTr.Common.opened(), true)
                        else Pair(PopupTr.Common.noConnection(), false)
                    }
                }

                check.found && titleId != null -> {
                    ActionButton(PopupTr.Common.linkTo(check.matchedTitle ?: PopupTr.AsianMedia.unknownTitle()), !isLoading && data.titles.isNotEmpty(), isLoading) {
                        runAction {
                            val response = ApiClient.linkPublication(
                                PublicationLinkRequest(
                                    titleId = titleId,
                                    titles = data.titles,
                                    type = data.type,
                                    externalId = data.externalId
                                )
                            )
                            Pair(response.message, response.success)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { runAction(addAsNew) },
                        enabled = !isLoading && data.titles.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(PopupTr.AsianMedia.addAsNew())
                    }
                }

                else -> ActionButton(PopupTr.Common.addToAugustus(), !isLoading && data.titles.isNotEmpty(), isLoading) {
                    runAction(addAsNew)
                }
            }

            // Status Message
            statusMessage?.let { (message, isSuccess) -> StatusMessage(message, isSuccess) }
        }
    }

    /** Znaleziony tytuł i, jeśli ma, jego publikacje ze statusami. */
    private fun foundLines(check: PublicationCheckResponse): List<String> = listOfNotNull(
        PopupTr.AsianMedia.found(check.matchedTitle ?: PopupTr.AsianMedia.unknownTitle()),
        check.publications.takeIf { it.isNotEmpty() }
            ?.joinToString(" · ") { "${it.type.toDisplayString()}: ${it.status.toDisplayString()}" }
    )
}
