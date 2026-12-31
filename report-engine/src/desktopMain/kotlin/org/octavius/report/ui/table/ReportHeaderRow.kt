package org.octavius.report.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import org.octavius.report.ColumnWidth
import org.octavius.report.ReportEvent
import org.octavius.report.component.LocalReportHandler
import org.octavius.report.component.ReportState

@Composable
fun ReportHeaderRow(
    reportState: ReportState,
    visibleColumns: List<String>
) {
    val reportHandler = LocalReportHandler.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(vertical = 8.dp)
    ) {
        visibleColumns.forEachIndexed { index, key ->
            val column = reportHandler.reportStructure.getColumn(key)
            val width = reportState.widthOf(key, column)
            var cellPixels by remember { mutableStateOf(0) }

            column.RenderHeader(
                reportHandler::onEvent,
                key,
                reportState,
                columnWidth(width).onSizeChanged { cellPixels = it.width }
            )

            // Separator między kolumnami w nagłówku (oprócz ostatniej). Leży nad komórkami, bo uchwyt z niego wystaje.
            if (index < visibleColumns.size - 1) {
                val nextKey = visibleColumns[index + 1]
                val nextWidth = reportState.widthOf(nextKey, reportHandler.reportStructure.getColumn(nextKey))

                Box(
                    modifier = Modifier
                        .zIndex(1f)
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
                ) {
                    if (width is ColumnWidth.Flexible && nextWidth is ColumnWidth.Flexible) {
                        ColumnResizeHandle(
                            leftWeight = width.weight,
                            rightWeight = nextWidth.weight,
                            pixelsPerWeight = cellPixels / width.weight,
                            onResize = { left, right ->
                                val weights = reportState.columnWeights + (key to left) + (nextKey to right)
                                reportHandler.onEvent(ReportEvent.ColumnWeightsChanged(weights))
                            },
                            onReset = {
                                val weights = reportState.columnWeights - key - nextKey
                                reportHandler.onEvent(ReportEvent.ColumnWeightsChanged(weights))
                            }
                        )
                    }
                }
            }
        }
    }
}
