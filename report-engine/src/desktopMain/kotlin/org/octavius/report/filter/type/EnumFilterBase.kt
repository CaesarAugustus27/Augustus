package org.octavius.report.filter.type

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.octaviusframework.client.query.QueryFragment
import io.github.octaviusframework.client.query.withParam
import org.octavius.domain.EnumWithFormatter
import org.octavius.report.filter.CheckboxRow
import org.octavius.report.filter.Filter
import org.octavius.report.filter.FilterOperator
import org.octavius.report.filter.FilterState
import org.octavius.report.localization.ReportTr
import kotlin.reflect.KClass

/** Filtr z zaznaczaniem wartości enuma. Porównuje z nimi całą kolumnę, także gdy jest tablicą. */
abstract class EnumFilterBase<E>(
    operators: List<FilterOperator>,
    enumClass: KClass<E>
) : Filter(operators, perElement = false) where E : Enum<E>, E : EnumWithFormatter<E> {

    private val constants: List<E> = enumClass.java.enumConstants.toList()

    /** Warunek na kolumnę, gdy parametr jest tablicą zaznaczonych wartości. */
    protected abstract fun sql(column: String, operator: FilterOperator, parameter: String): String

    /** Nazwa, której w enumie już nie ma, przepada. */
    private fun selected(state: FilterState): List<E> =
        state.values.mapNotNull { name -> constants.find { it.name == name } }

    final override fun condition(x: String, parameter: String, state: FilterState): QueryFragment? {
        val selected = selected(state).ifEmpty { return null }
        return sql(x, state.operator, parameter) withParam (parameter to selected)
    }

    @Composable
    final override fun ValuesField(state: FilterState, onChange: (FilterState) -> Unit) {
        val selected = selected(state)

        Text(
            text = ReportTr.Filter.Enum.selectValues(),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        constants.forEach { constant ->
            CheckboxRow(constant.toDisplayString(), checked = constant in selected) { checked ->
                val values = if (checked) selected + constant else selected - constant
                onChange(state.copy(values = values.map { it.name }))
            }
        }
    }
}
