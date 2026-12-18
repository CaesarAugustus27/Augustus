package org.octavius.report.column.type.special

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import org.octavius.report.ReportEvent
import org.octavius.report.component.ReportState

/**
 * Specjalna kolumna z checkboxem zaznaczającym wiersz. Checkbox w nagłówku zaznacza albo odznacza całą bieżącą
 * stronę, a wierszy zaznaczonych na innych stronach nie rusza.
 *
 * @param rowKey Kolumna wyniku zapytania, która identyfikuje wiersz.
 */
class SelectionColumn(
    private val rowKey: String
) : SpecialColumn(
    width = 60.dp
) {

    @Composable
    override fun RenderHeader(
        onEvent: (ReportEvent) -> Unit,
        columnKey: String,
        reportState: ReportState,
        modifier: Modifier
    ) {
        val page = reportState.data.associateBy { it.getValue(rowKey) }
        val selectedOnPage = page.keys.count { it in reportState.selectedRows }

        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            // Z domyślnym polem dotyku checkbox podwyższa cały nagłówek
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                TriStateCheckbox(
                    state = when (selectedOnPage) {
                        0 -> ToggleableState.Off
                        page.size -> ToggleableState.On
                        else -> ToggleableState.Indeterminate
                    },
                    enabled = page.isNotEmpty(),
                    onClick = {
                        val selected = reportState.selectedRows
                        onEvent(
                            ReportEvent.SelectionChanged(
                                if (selectedOnPage == page.size) selected - page.keys else selected + page
                            )
                        )
                    }
                )
            }
        }
    }

    @Composable
    override fun RenderCell(
        item: Any?,
        reportState: ReportState,
        onEvent: (ReportEvent) -> Unit,
        modifier: Modifier
    ) {
        @Suppress("UNCHECKED_CAST")
        val rowData = item as? Map<String, Any?> ?: return
        val key = rowData.getValue(rowKey)

        Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Checkbox(
                checked = key in reportState.selectedRows,
                onCheckedChange = { checked ->
                    val selected = reportState.selectedRows
                    onEvent(ReportEvent.SelectionChanged(if (checked) selected + (key to rowData) else selected - key))
                }
            )
        }
    }
}
