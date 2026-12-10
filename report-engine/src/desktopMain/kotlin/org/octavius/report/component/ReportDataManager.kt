package org.octavius.report.component

import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import io.github.octaviusframework.client.OctaviusClient
import io.github.octaviusframework.client.dbResult
import io.github.octaviusframework.client.getOrElse
import io.github.octaviusframework.client.query.QueryFragment
import io.github.octaviusframework.client.query.join
import org.octavius.report.ReportDataResult
import org.octavius.report.configuration.SortDirection
import org.octavius.report.filter.Filter
import org.octavius.report.filter.data.FilterData

/**
 * Manager odpowiedzialny za budowanie zapytań SQL i pobieranie danych dla raportów.
 *
 * ReportDataManager:
 * - Buduje dynamiczne zapytania SQL na podstawie filtrów, sortowania i wyszukiwania
 * - Zarządza paginacją (oblicza całkowitą liczbę elementów)
 * - Łączy różne typy filtrów w spójne klauzule WHERE
 * - Obsługuje globalne wyszukiwanie po wszystkich kolumnach
 * - Wykonuje zapytania przez OctaviusClient, zwracając porażkę bazy jako ReportDataResult.Failure
 *
 * Proces pobierania danych:
 * 1. Buduje klauzulę WHERE na podstawie filtrów i wyszukiwania
 * 2. Składa zapytanie strony z ORDER BY i LIMIT/OFFSET
 * 3. Liczy wiersze wszystkich stron jego `toCountQuery()`
 * 4. Jeśli są dane, wykonuje samo zapytanie strony
 *
 * @param reportStructure Definicja struktury raportu z zapytaniem bazowym i kolumnami.
 */
class ReportDataManager(
    val reportStructure: ReportStructure
) : KoinComponent {
    val db: OctaviusClient by inject()
    private fun <T : FilterData> getQueryFragment(
        columnName: String,
        filter: Filter<T>,
        data: FilterData
    ): QueryFragment? {
        @Suppress("UNCHECKED_CAST")
        val specificData = data as T

        return filter.createQueryFragment(columnName, specificData)
    }

    private fun buildFilterClause(reportState: ReportState): QueryFragment {
        val columnFilters = reportState.filterData.mapNotNull { (columnKey, filterData) ->
            val column = reportStructure.getColumn(columnKey)
            getQueryFragment(columnKey, column.filter!!, filterData)
        }.join(" AND ")

        val searchFilter = reportStructure.getQuickSearchFilter(reportState.searchQuery)

        return listOf(searchFilter, columnFilters).join(" AND ")
    }

    private fun buildOrderClause(reportState: ReportState): String {
        if (reportState.sortOrder.isEmpty()) return ""

        val sortDirectionMap = mapOf(
            SortDirection.Descending to "DESC",
            SortDirection.Ascending to "ASC"
        )

        val orderFragments = reportState.sortOrder.map { (columnKey, direction) ->
            "$columnKey ${sortDirectionMap[direction]}"
        }

        return orderFragments.joinToString(", ")
    }

    fun fetchData(reportState: ReportState): ReportDataResult {
        val query = reportStructure.queryFragment
        val filterClause = buildFilterClause(reportState)
        val params = query.params + filterClause.params
        val pagination = reportState.pagination

        val page = db.select("*").fromSubquery(query.sql)
            .where(filterClause.sql) // builder grzecznie nie weźmie pustych wartości
            .orderBy(buildOrderClause(reportState))
            .page(pagination.currentPage, pagination.pageSize)

        return dbResult {
            val totalItems = page.toCountQuery().fetchFieldStrict<Long>(params)
            val totalPages = if (totalItems == 0L) 0 else (totalItems + pagination.pageSize - 1) / pagination.pageSize
            val rows = if (totalItems == 0L) emptyList() else page.fetchObjects<Map<String, Any?>>(params)
            ReportDataResult.Success(rows, pagination.copy(totalItems = totalItems, totalPages = totalPages))
        }.getOrElse { ReportDataResult.Failure(it.error) }
    }
}