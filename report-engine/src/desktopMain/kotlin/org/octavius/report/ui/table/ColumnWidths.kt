package org.octavius.report.ui.table

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import org.octavius.report.ColumnWidth
import java.awt.Cursor

private val HANDLE_WIDTH = 9.dp
private val MIN_COLUMN_WIDTH = 48.dp

/** Szerokość komórki, ta sama w nagłówku i w wierszach. */
internal fun RowScope.columnWidth(width: ColumnWidth): Modifier = when (width) {
    is ColumnWidth.Fixed -> Modifier.width(width.width)
    is ColumnWidth.Flexible -> Modifier.weight(width.weight)
}

/**
 * Uchwyt na granicy dwóch kolumn. Przeciąganie przenosi wagę z jednej na drugą, więc pozostałe stoją w miejscu.
 *
 * Jest szerszy od kreski, na której leży, i wystaje z niej na obie strony.
 *
 * @param pixelsPerWeight Ile pikseli przypada teraz na jednostkę wagi.
 * @param onResize Nowe wagi lewej i prawej kolumny.
 * @param onReset Podwójne kliknięcie.
 */
@Composable
internal fun ColumnResizeHandle(
    leftWeight: Float,
    rightWeight: Float,
    pixelsPerWeight: Float,
    onResize: (left: Float, right: Float) -> Unit,
    onReset: () -> Unit
) {
    val currentLeft by rememberUpdatedState(leftWeight)
    val currentRight by rememberUpdatedState(rightWeight)
    val currentScale by rememberUpdatedState(pixelsPerWeight)
    val currentOnResize by rememberUpdatedState(onResize)
    val currentOnReset by rememberUpdatedState(onReset)

    Box(
        modifier = Modifier
            .requiredWidth(HANDLE_WIDTH)
            .fillMaxHeight()
            .pointerHoverIcon(PointerIcon(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR)))
            .pointerInput(Unit) {
                // Liczy się od początku przeciągania, żeby po dojściu do minimum granica czekała na kursor.
                var startLeft = 0f
                var total = 0f
                var scale = 0f
                var minimum = 0f
                var dragged = 0f

                detectHorizontalDragGestures(
                    onDragStart = {
                        startLeft = currentLeft
                        total = currentLeft + currentRight
                        scale = currentScale
                        // Kolumna, która już jest węższa od minimum, może taka zostać.
                        minimum = minOf(MIN_COLUMN_WIDTH.toPx() / scale, currentLeft, currentRight)
                        dragged = 0f
                    }
                ) { change, amount ->
                    change.consume()
                    dragged += amount
                    val left = (startLeft + dragged / scale).coerceIn(minimum, total - minimum)
                    currentOnResize(left, total - left)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { currentOnReset() })
            }
    )
}
