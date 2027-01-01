package org.octavius.report.component

import org.octavius.report.ColumnWidth
import org.octavius.report.ReportPaginationState
import org.octavius.report.column.ReportColumn
import org.octavius.report.configuration.SortDirection
import org.octavius.report.filter.FilterState

/**
 * Reaktywny stan raportu przechowujący wszystkie dane potrzebne do renderowania tabeli.
 *
 * ReportState to niezmutowalna klasa danych implementująca wzorzec jednokierunkowego
 * przepływu danych (unidirectional data flow). Każda zmiana tworzy nowy obiekt stanu.
 *
 * Składa się z następujących sekcji:
 * - **Dane i stan**: Dane tabeli, ładowanie
 * - **Paginacja**: Aktualna strona, rozmiar strony, całkowita liczba elementów
 * - **Kolumny**: Kolejność, widoczność i szerokości kolumn
 * - **Filtrowanie**: Stany wszystkich filtrów kolumn i wyszukiwania globalnego
 * - **Sortowanie**: Aktualnie aktywne kryteria sortowania
 *
 */
data class ReportState(
    val data: List<Map<String, Any?>> = emptyList(),
    val isLoading: Boolean = false,
    // Czy domyślny układ jest już wczytany. Wcześniej tabela nie wie, które kolumny pokazać.
    val isLayoutLoaded: Boolean = false,
    //-----------------------------------------------------Stronicowanie------------------------------------------------
    val pagination: ReportPaginationState = ReportPaginationState(),
    //------------------------------------------------Widoczne kolumny--------------------------------------------------
    // Klucze wszystkich kolumn w kolejności - tak żeby nie przejmować się czy są widoczne czy nie
    val columnKeysOrder: List<String> = emptyList(),
    // Aktualna kolejność widocznych kolumn
    val visibleColumns: Set<String> = emptySet(),
    // Oryginalna kolejność widocznych kolumn
    val originalVisibleColumns: Set<String> = emptySet(),
    // Wagi kolumn, którym użytkownik zmienił szerokość. Pozostałe mają wagę z definicji.
    val columnWeights: Map<String, Float> = emptyMap(),
    //----------------------------------------------Zmiany domyślnego SQLa----------------------------------------------
    // Kolejność sortowania
    val sortOrder: List<Pair<String, SortDirection>> = emptyList(),
    // Filtry, których użytkownik dotknął, pod kluczami kolumn. Pozostałe kolumny mają filtr domyślny, czyli pusty.
    val filters: Map<String, FilterState> = emptyMap(),
    // Wyszukiwanie ogólne - w pasku na górze
    val searchQuery: String = "",
    //-----------------------------------------------------Zaznaczenie--------------------------------------------------
    // Zaznaczone wiersze pod ich kluczami. Zmiana strony, filtra i wyszukiwania ich nie odznacza.
    val selectedRows: Map<Any?, Map<String, Any?>> = emptyMap()
) {

    /** Szerokość kolumny w tabeli, wspólna dla nagłówka i wierszy. */
    fun widthOf(columnKey: String, column: ReportColumn): ColumnWidth = when (val width = column.width) {
        is ColumnWidth.Fixed -> width
        is ColumnWidth.Flexible -> ColumnWidth.Flexible(columnWeights[columnKey] ?: width.weight)
    }

    companion object {
        fun initial(structure: ReportStructure): ReportState {
            val allColumns = structure.getAllColumns()
            return ReportState(
                isLoading = true,
                columnKeysOrder = allColumns.keys.toList(),
                visibleColumns = allColumns.keys.toSet(),
                originalVisibleColumns = allColumns.keys.toSet()
            )
        }
    }
}