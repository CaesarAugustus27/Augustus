package org.octavius.report.component

import androidx.compose.runtime.compositionLocalOf
import io.github.octaviusframework.driver.concurrent.OctaviusDispatchers
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.octavius.error.showError
import org.octavius.report.ReportEvent
import org.octavius.report.configuration.FilterConfig
import org.octavius.report.configuration.ReportConfiguration
import org.octavius.report.configuration.ReportConfigurationManager
import org.octavius.report.configuration.SortConfiguration
import org.octavius.report.configuration.SortDirection
import org.octavius.report.configuration.WidthConfiguration

val LocalReportHandler = compositionLocalOf<ReportHandler> { error("No ReportHandler provided") }

/**
 * Główny kontroler systemu raportowania - zarządza stanem i logiką biznesową raportów.
 *
 * ReportHandler jest centralnym komponentem systemu raportowania, który:
 * - Zarządza reaktywnym stanem raportu (dane, filtrowanie, sortowanie, paginacja)
 * - Obsługuje zdarzenia użytkownika i aktualizuje stan
 * - Koordynuje pobieranie danych z bazy przez DataManager
 * - Zarządza konfiguracją raportów (zapisywanie/ładowanie ustawień)
 *
 * Architektura oparta na wzorcu Redux:
 * 1. UI wysyła zdarzenia (ReportEvent) do handlera
 * 2. Handler redukuje stan na podstawie zdarzenia
 * 3. Jeśli potrzeba, wysyła żądanie pobrania danych
 * 4. UI automatycznie się przerysowuje na podstawie nowego stanu
 *
 * @param reportStructureBuilder Builder definicji struktury raportu (kolumny, zapytania, akcje).
 * @param handlerScope opcjonalny CoroutineScope
 */
class ReportHandler(
    reportStructureBuilder: ReportStructureBuilder,
    private val handlerScope: CoroutineScope = CoroutineScope(SupervisorJob() + OctaviusDispatchers.Virtual)
) {
    val reportStructure: ReportStructure = reportStructureBuilder.build()


    fun cancelJobs() {
        handlerScope.coroutineContext[Job]?.cancelChildren()
    }

    private var dataFetchJob: Job? = null

    // Inicjalizujemy stan początkowy.
    private val _state: MutableStateFlow<ReportState> = MutableStateFlow(ReportState.initial(reportStructure))
    val state = _state.asStateFlow()

    private val dataManager = ReportDataManager(reportStructure)

    //------------------------------------------Event Handling----------------------------------------------------------

    /**
     * Główna metoda obsługi zdarzeń użytkownika.
     *
     * Implementuje wzorzec Redux/MVI:
     * 1. Redukuje aktualny stan z nowym zdarzeniem
     * 2. Aktualizuje stan tylko jeśli nastąpiła zmiana
     * 3. Sprawdza czy zdarzenie wymaga przeładowania danych z bazy
     * 4. Jeśli tak, uruchamia asynchroniczne pobieranie
     *
     * @param event Zdarzenie użytkownika do przetworzenia.
     */
    fun onEvent(event: ReportEvent) {
        val currentState = _state.value
        val newState = reduceState(currentState, event)
        
        // Aktualizuj stan
        if (newState != currentState) {
            _state.value = newState
        }
        
        // Sprawdź czy event wymaga przeładowania danych
        if (event.triggersDataReload()) {
            fetchData()
        }
    }

    private fun reduceState(currentState: ReportState, event: ReportEvent): ReportState {
        return when (event) {
            is ReportEvent.SearchQueryChanged -> currentState.copy(
                searchQuery = event.query,
                pagination = currentState.pagination.resetPage()
            )
            is ReportEvent.FilterChanged -> {
                val newFilters = currentState.filters + (event.columnKey to event.newState)
                currentState.copy(filters = newFilters, pagination = currentState.pagination.resetPage())
            }
            is ReportEvent.ClearFilter -> {
                val newFilters = currentState.filters - event.columnKey
                currentState.copy(filters = newFilters, pagination = currentState.pagination.resetPage())
            }
            is ReportEvent.PageChanged -> currentState.copy(
                pagination = currentState.pagination.copy(currentPage = event.newPage)
            )
            is ReportEvent.PageSizeChanged -> currentState.copy(
                pagination = currentState.pagination.copy(pageSize = event.newSize).resetPage()
            )
            is ReportEvent.SortOrderChanged -> currentState.copy(
                sortOrder = event.newSortOrder,
                pagination = currentState.pagination.resetPage()
            )
            is ReportEvent.ColumnOrderChanged -> currentState.copy(columnKeysOrder = event.newColumnOrder)
            is ReportEvent.ColumnVisibilityChanged -> currentState.copy(visibleColumns = event.newVisibleColumns)
            is ReportEvent.ColumnWeightsChanged -> currentState.copy(columnWeights = event.newColumnWeights)
            is ReportEvent.SelectionChanged -> currentState.copy(selectedRows = event.newSelectedRows)
            is ReportEvent.ApplyConfiguration -> applyConfiguration(currentState, event.configuration)
            // Eventy które nie zmieniają stanu bezpośrednio
            is ReportEvent.Initialize -> currentState
        }
    }

    private fun fetchData() {
        dataFetchJob?.cancel()
        dataFetchJob = handlerScope.launch {
            _state.value = _state.value.copy(isLoading = true)

            val page = try {
                loadDefaultConfiguration()
                dataManager.fetchData(_state.value)
            } catch (e: Exception) {
                // Porażka zapytania, na które nikt już nie czeka, przepada razem z nim.
                ensureActive()
                showError(e)
                _state.value = _state.value.copy(isLoading = false, isLayoutLoaded = true)
                return@launch
            }

            // Zapytanie blokuje, więc anulowanie go nie przerywa. Job anulowany w trakcie, bo przyszło nowsze
            // zapytanie, kończy się tutaj i nie nadpisuje jego wyniku.
            ensureActive()

            // Zaznaczone wiersze, które przyszły ponownie, biorą nowe dane.
            val current = _state.value
            val selectedRows = if (current.selectedRows.isEmpty()) current.selectedRows else {
                val fresh = page.data.associateBy { it.getValue(reportStructure.rowKey) }
                current.selectedRows.mapValues { (key, row) -> fresh[key] ?: row }
            }
            _state.value = current.copy(
                isLoading = false,
                data = page.data,
                pagination = page.pagination,
                selectedRows = selectedRows
            )
        }
    }

    //-------------------------------------------Configuration----------------------------------------------------------

    private fun applyConfiguration(state: ReportState, configuration: ReportConfiguration): ReportState {
        // Układ mógł powstać przy innym zestawie kolumn. Filtry, sortowanie, szerokość i widoczność kolumn, których
        // już nie ma, odpadają.
        val allColumnKeys = reportStructure.getAllColumns().keys

        // Odpada też filtr z operatorem, którego kolumna nie ma, bo zmieniła typ.
        val newFilters = configuration.filters
            .filter { (columnName, filterState) ->
                columnName in allColumnKeys &&
                    filterState.operator in reportStructure.getColumn(columnName).filter?.operators.orEmpty()
            }
            .associate { (columnName, filterState) -> columnName to filterState }

        // Kolumny dodane później trafiają na koniec jako ukryte, bo zarządzanie kolumnami pokazuje tylko
        // columnKeysOrder i inaczej nie dałoby się ich włączyć. Kolumn specjalnych zarządzanie kolumnami nie
        // pokazuje, więc układ o nich nie decyduje.
        val specialColumnKeys = reportStructure.specialColumnKeys
        val manageableColumnKeys = reportStructure.manageableColumnKeys
        val columnOrder = specialColumnKeys +
                configuration.columnOrder.filter { it in manageableColumnKeys } +
                (manageableColumnKeys - configuration.columnOrder.toSet())

        return state.copy(
            pagination = state.pagination.copy(currentPage = 0, pageSize = configuration.pageSize),
            visibleColumns = (specialColumnKeys + configuration.visibleColumns.filter { it in manageableColumnKeys }).toSet(),
            columnKeysOrder = columnOrder,
            columnWeights = configuration.columnWidths.filter { it.columnName in allColumnKeys }
                .associate { (columnName, weight) -> columnName to weight },
            sortOrder = configuration.sortOrder.filter { it.columnName in allColumnKeys }
                .map { (columnName, sortDirection) -> columnName to sortDirection },
            filters = newFilters
        )
    }

    /** Bieżący układ pod podaną nazwą. Z filtrów trafiają do niego tylko te, które coś zawężają. */
    fun currentConfiguration(name: String, description: String?, isDefault: Boolean): ReportConfiguration {
        val state = _state.value
        val activeFilters = state.filters.filter { (columnKey, filterState) ->
            reportStructure.getColumn(columnKey).filter?.query(columnKey, filterState) != null
        }
        return ReportConfiguration(
            name = name,
            reportName = reportStructure.reportName,
            description = description,
            isDefault = isDefault,
            visibleColumns = state.visibleColumns.toList(),
            columnOrder = state.columnKeysOrder,
            columnWidths = state.columnWeights.map { (columnKey, weight) -> WidthConfiguration(columnKey, weight) },
            sortOrder = state.sortOrder.map { (columnKey, direction) -> SortConfiguration(columnKey, direction) },
            pageSize = state.pagination.pageSize,
            filters = activeFilters.map { (columnKey, filterState) -> FilterConfig(columnKey, filterState) }
        )
    }

    /** Domyślny układ wczytuje się raz, przed pierwszym zapytaniem. Powrót na ekran go nie przywraca. */
    private suspend fun loadDefaultConfiguration() {
        if (_state.value.isLayoutLoaded) return
        val configuration = ReportConfigurationManager.loadDefaultConfiguration(reportStructure.reportName)
        val state = _state.value
        _state.value = (configuration?.let { applyConfiguration(state, it) } ?: state).copy(isLayoutLoaded = true)
    }

    //-------------------------------------Sorting and visibility handling----------------------------------------------

    fun toggleColumnVisibility(
        columnKey: String,
        isVisible: Boolean
    ) {
        if (isVisible) {
            val visibleColumns = state.value.visibleColumns.toMutableSet()
            visibleColumns.remove(columnKey)
            onEvent(ReportEvent.ColumnVisibilityChanged(visibleColumns.toSet()))
        } else {
            val visibleColumns = state.value.visibleColumns.toMutableSet()
            visibleColumns.add(columnKey)
            onEvent(ReportEvent.ColumnVisibilityChanged(visibleColumns.toSet()))
        }
    }

    fun reorderColumns(fromIndex: Int, toIndex: Int) {
        val columnKeysOrder = state.value.columnKeysOrder.toMutableList()
        val item = columnKeysOrder.removeAt(fromIndex)
        columnKeysOrder.add(toIndex, item)
        onEvent(ReportEvent.ColumnOrderChanged(columnKeysOrder))
    }

    fun updateSortDirection(
        columnKey: String,
        newDirection: SortDirection
    ) {
        val currentSort = state.value.sortOrder.toMutableList()
        val index = currentSort.indexOfFirst { it.first == columnKey }
        if (index >= 0) {
            currentSort[index] = columnKey to newDirection
            onEvent(ReportEvent.SortOrderChanged(currentSort))
        }
    }

    fun removeSortColumn(
        columnKey: String
    ) {
        val newSort = state.value.sortOrder.filter { it.first != columnKey }
        onEvent(ReportEvent.SortOrderChanged(newSort))
    }

    fun addSortColumn(
        columnKey: String
    ): Boolean {
        val currentSort = state.value.sortOrder
        if (!currentSort.any { it.first == columnKey }) {
            val newSort = state.value.sortOrder.toMutableList()
            newSort.add(columnKey to SortDirection.Ascending)
            onEvent(ReportEvent.SortOrderChanged(newSort))
            return true
        }
        return false
    }

    fun reorderSortColumns(
        fromIndex: Int,
        toIndex: Int,
    ) {
        val newSort = state.value.sortOrder.toMutableList()
        val item = newSort.removeAt(fromIndex)
        newSort.add(toIndex, item)
        onEvent(ReportEvent.SortOrderChanged(newSort))
    }

}
