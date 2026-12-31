package org.octavius.report.filter.type

import org.octavius.domain.EnumWithFormatter
import org.octavius.report.filter.FilterOperator
import kotlin.reflect.KClass

class EnumFilter<E>(enumClass: KClass<E>) : EnumFilterBase<E>(
    operators = listOf(FilterOperator.OneOf, FilterOperator.NoneOf),
    enumClass
) where E : Enum<E>, E : EnumWithFormatter<E> {

    override fun sql(column: String, operator: FilterOperator, parameter: String): String = when (operator) {
        FilterOperator.OneOf -> "$column = ANY(@$parameter)"
        FilterOperator.NoneOf -> "$column <> ALL(@$parameter)"
        else -> unsupported(operator)
    }
}
