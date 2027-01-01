package org.octavius.report.filter.type

import org.octavius.domain.EnumWithFormatter
import org.octavius.report.filter.Filter
import org.octavius.report.filter.FilterOperator
import kotlin.reflect.KClass

/** Filtr kolumny z tablicą enumów. */
class EnumListFilter<E>(enumClass: KClass<E>) : EnumFilterBase<E>(
    operators = listOf(FilterOperator.HasAny, FilterOperator.HasAll, FilterOperator.HasOnly, FilterOperator.HasNone),
    enumClass
) where E : Enum<E>, E : EnumWithFormatter<E> {

    override fun asList(): Filter = this

    override fun sql(column: String, operator: FilterOperator, parameter: String): String = when (operator) {
        FilterOperator.HasAny -> "$column && @$parameter"
        FilterOperator.HasAll -> "$column @> @$parameter"
        FilterOperator.HasOnly -> "$column <@ @$parameter"
        FilterOperator.HasNone -> "NOT ($column && @$parameter)"
        else -> unsupported(operator)
    }
}
