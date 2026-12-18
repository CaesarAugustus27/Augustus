package org.octavius.report.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.octavius.error.rememberSupervisedCoroutineScope
import org.octavius.report.ReportEvent
import org.octavius.report.ReportSelectionAction
import org.octavius.report.ReportSelectionContext
import org.octavius.report.localization.ReportTr

/**
 * Pasek z liczbą zaznaczonych wierszy i akcjami na nich. Stoi na dole, bo nad tabelą przesuwałby wiersze spod
 * kursora przy pierwszym zaznaczeniu.
 */
@Composable
fun SelectionBar(
    selectedRows: Map<Any?, Map<String, Any?>>,
    actions: List<ReportSelectionAction>,
    onEvent: (ReportEvent) -> Unit
) {
    val scope = rememberSupervisedCoroutineScope()
    if (selectedRows.isEmpty()) return

    Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(ReportTr.Report.Selection.selected(selectedRows.size), modifier = Modifier.weight(1f))
            actions.forEach { action ->
                Button(
                    onClick = { action.execute(ReportSelectionContext(selectedRows.values.toList(), onEvent, scope)) },
                    enabled = selectedRows.size >= action.minRows
                ) {
                    action.icon?.let {
                        Icon(it, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    }
                    Text(action.label)
                }
            }
            TextButton(onClick = { onEvent(ReportEvent.SelectionChanged(emptyMap())) }) {
                Text(ReportTr.Report.Selection.clear())
            }
        }
    }
}
