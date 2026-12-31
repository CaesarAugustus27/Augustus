package org.octavius.report

import org.octavius.report.configuration.ReportConfiguration
import org.octavius.report.configuration.SortDirection
import org.octavius.report.filter.FilterState

/**
 * Definiuje wszystkie możliwe akcje/intencje użytkownika,
 * które mogą zmienić stan raportu.
 */
sealed interface ReportEvent {
    
    fun triggersDataReload(): Boolean = when (this) {
        is Initialize, is SearchQueryChanged,
        is PageChanged, is PageSizeChanged, is SortOrderChanged,
        is FilterChanged, is ClearFilter, is ApplyConfiguration -> true

        is ColumnVisibilityChanged, is ColumnOrderChanged, is ColumnWeightsChanged, is SelectionChanged -> false
    }
    // Inicjalizacja i odświeżanie
    object Initialize : ReportEvent

    // Wyszukiwanie
    data class SearchQueryChanged(val query: String) : ReportEvent

    // Paginacja
    data class PageChanged(val newPage: Long) : ReportEvent
    data class PageSizeChanged(val newSize: Long) : ReportEvent

    // Sortowanie
    data class SortOrderChanged(val newSortOrder: List<Pair<String, SortDirection>>) : ReportEvent

    // Filtry
    data class FilterChanged(val columnKey: String, val newState: FilterState) : ReportEvent
    data class ClearFilter(val columnKey: String) : ReportEvent

    // Zarządzanie kolumnami
    data class ColumnVisibilityChanged(val newVisibleColumns: Set<String>) : ReportEvent
    data class ColumnOrderChanged(val newColumnOrder: List<String>) : ReportEvent
    data class ColumnWeightsChanged(val newColumnWeights: Map<String, Float>) : ReportEvent

    // Zaznaczenie wierszy: dane wiersza pod jego kluczem
    data class SelectionChanged(val newSelectedRows: Map<Any?, Map<String, Any?>>) : ReportEvent

    // Konfiguracje
    data class ApplyConfiguration(val configuration: ReportConfiguration) : ReportEvent
}