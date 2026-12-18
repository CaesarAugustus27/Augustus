package org.octavius.report

import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.CoroutineScope
import org.octavius.error.showUnhandledError

/**
 * Definiuje pojedynczą akcję na zaznaczonych wierszach raportu.
 *
 * @param label Tekst przycisku na pasku zaznaczenia.
 * @param icon Opcjonalna ikona przycisku.
 * @param minRows Od ilu zaznaczonych wierszy przycisk jest aktywny.
 * @param action Logika do wykonania, otrzymuje ReportSelectionContext.
 */
data class ReportSelectionAction(
    val label: String,
    val icon: ImageVector? = null,
    val minRows: Int = 1,
    val action: ReportSelectionContext.() -> Unit
) {
    /**
     * Wykonuje akcję. Wyjątek z niej kończy się dialogiem błędu, a nie zamknięciem okna.
     */
    internal fun execute(context: ReportSelectionContext) {
        try {
            context.action()
        } catch (e: Exception) {
            showUnhandledError(e)
        }
    }
}

/**
 * Kontekst dostarczany do akcji na zaznaczonych wierszach.
 *
 * @param rows Dane zaznaczonych wierszy w kolejności zaznaczania, także tych spoza bieżącej strony i filtra.
 * @param coroutineScope Scope do uruchamiania operacji asynchronicznych. Wyjątek z korutyny
 * odpalonej w nim kończy się dialogiem błędu (patrz `rememberSupervisedCoroutineScope`).
 */
data class ReportSelectionContext(
    val rows: List<Map<String, Any?>>,
    val onEvent: (ReportEvent) -> Unit,
    val coroutineScope: CoroutineScope
) {
    /** Odznacza wiersze i wczytuje dane od nowa. Do wywołania, gdy akcja zmieniła dane. */
    fun finish() {
        onEvent(ReportEvent.SelectionChanged(emptyMap()))
        onEvent(ReportEvent.Initialize)
    }
}
