package org.octavius.report.configuration

import org.octavius.report.filter.FilterState
import io.github.octaviusframework.annotation.PgCompositeType
import io.github.octaviusframework.annotation.PgEnumType

data class ReportConfiguration(
    val id: Int? = null,
    val name: String,
    val reportName: String,
    val description: String? = null,
    val isDefault: Boolean = false,
    val visibleColumns: List<String>,
    val columnOrder: List<String>,
    val columnWidths: List<WidthConfiguration>,
    val sortOrder: List<SortConfiguration>,
    val pageSize: Long,
    val filters: List<FilterConfig>
)

@PgEnumType
enum class SortDirection {
    Ascending, // Rosnąca
    Descending // Malejąca
}

@PgCompositeType
data class SortConfiguration(
    val columnName: String,
    val sortDirection: SortDirection
)

/** Waga kolumny, której użytkownik zmienił szerokość. */
@PgCompositeType
data class WidthConfiguration(
    val columnName: String,
    val weight: Float
)

@PgCompositeType
data class FilterConfig(
    val columnName: String,
    val state: FilterState
)