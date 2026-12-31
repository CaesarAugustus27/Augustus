package org.octavius.report.column

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.octavius.localization.Tr
import org.octavius.report.ColumnWidth
import org.octavius.report.ReportEvent
import org.octavius.report.component.ReportState
import org.octavius.report.filter.Filter
import org.octavius.report.localization.ReportTr

/**
 * Klasa bazowa dla wszystkich kolumn w systemie raportowania.
 * Definiuje wspólną funkcjonalność dla wyświetlania danych w tabeli z obsługą filtrowania i sortowania.
 * 
 * @param header Nagłówek kolumny wyświetlany w tabeli
 * @param width Szerokość kolumny (stała lub elastyczna)
 * @param filterable Czy kolumna może być filtrowana
 * @param sortable Czy kolumna może być sortowana
 */
abstract class ReportColumn(
    val header: String,
    val width: ColumnWidth,
    val filterable: Boolean,
    val sortable: Boolean
) {

    /** Filtr kolumny albo `null`, gdy nie jest [filterable]. */
    val filter: Filter? by lazy {
        if (filterable) createFilter(isList = false) else null
    }

    /**
     * Tworzy filtr dla typu danych tej kolumny.
     *
     * @param isList Czy filtr ma działać na tablicy wartości tego typu.
     */
    abstract fun createFilter(isList: Boolean): Filter

    /**
     * Renderuje nagłówek kolumny z obsługą menu filtrowania.
     * Automatycznie wyświetla ikone aktywnego filtra i obsługuje kliknięcia w nagłówek.
     * 
     * @param onEvent Funkcja obsługi zdarzeń raportu
     * @param columnKey Klucz kolumny w systemie raportów/nazwa kolumny w bazie danych
     * @param reportState Stan raportu zawierający dane filtrów
     * @param modifier Modyfikator Compose
     */
    @Composable
    open fun RenderHeader(
        onEvent: (ReportEvent) -> Unit,
        columnKey: String,
        reportState: ReportState,
        modifier: Modifier
    ) {
        val filter = filter
        val filterState = reportState.filters[columnKey]
        val isFiltered = filter != null && filterState != null && filter.query(columnKey, filterState) != null

        var showColumnMenu by remember { mutableStateOf(false) }

        Box(
            modifier = modifier
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = if (filterState != null) {
                    Modifier.clickable { showColumnMenu = true }
                } else Modifier
            ) {
                Text(
                    text = header,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )

                // Wskaźnik aktywnego filtra
                if (isFiltered) {
                    Icon(
                        imageVector = Icons.Default.FilterAlt,
                        contentDescription = ReportTr.Filter.General.active(),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Menu filtra dla kolumny
            if (filter != null && filterState != null) {
                DropdownMenu(
                    expanded = showColumnMenu,
                    onDismissRequest = { showColumnMenu = false }
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = ReportTr.Filter.General.label() + " $header",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        filter.Popup(filterState) { onEvent(ReportEvent.FilterChanged(columnKey, it)) }

                        // Przycisk wyczyść filtr
                        if (isFiltered) {
                            Row(
                                modifier = Modifier.padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        onEvent.invoke(ReportEvent.ClearFilter(columnKey))
                                        showColumnMenu = false
                                    }
                                ) {
                                    Text(ReportTr.Filter.General.clear())
                                }

                                Button(
                                    onClick = { showColumnMenu = false }
                                ) {
                                    Text(Tr.Action.close())
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Renderuje zawartość komórki dla danego elementu danych.
     * Musi być zaimplementowana przez klasy potomne.
     * 
     * @param item Obiekt danych do wyświetlenia w komórce
     * @param modifier Modyfikator Compose dla komórki
     */
    @Composable
    abstract fun RenderCell(item: Any?, modifier: Modifier)
}