package org.octavius.report.filter.type

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.octaviusframework.client.query.QueryFragment
import io.github.octaviusframework.client.query.withParam
import io.github.octaviusframework.client.query.withParams
import org.octavius.report.filter.Filter
import org.octavius.report.filter.FilterOperator
import org.octavius.report.filter.FilterState
import org.octavius.report.localization.ReportTr

/**
 * Filtr wartości, które da się uporządkować: porównania z jednym polem i zakres z polami „od” i „do”.
 *
 * @param T Typ wartości.
 */
abstract class ComparisonFilter<T : Any>(isList: Boolean) : Filter(
    operators = if (isList) COMPARISONS - setOf(FilterOperator.NotEquals, FilterOperator.OutsideRange) else COMPARISONS,
    perElement = isList
) {

    /** Odczyt wartości ze stanu. `null` dla tekstu, który nie jest wartością tego typu. */
    protected abstract fun parse(text: String): T?

    /** Zapis wartości, który [parse] odczyta z powrotem. */
    protected abstract fun format(value: T): String

    @Composable
    protected abstract fun ValueField(value: T?, label: String, modifier: Modifier, onValueChange: (T?) -> Unit)

    private fun valueAt(state: FilterState, index: Int): T? = state.values.getOrNull(index)?.let(::parse)

    //---------------------------------------------------------SQL------------------------------------------------------

    final override fun condition(x: String, parameter: String, state: FilterState): QueryFragment? =
        when (state.operator) {
            FilterOperator.Equals -> comparison(x, "=", parameter, state)
            FilterOperator.NotEquals -> comparison(x, "<>", parameter, state)
            FilterOperator.LessThan -> comparison(x, "<", parameter, state)
            FilterOperator.LessOrEqual -> comparison(x, "<=", parameter, state)
            FilterOperator.GreaterThan -> comparison(x, ">", parameter, state)
            FilterOperator.GreaterOrEqual -> comparison(x, ">=", parameter, state)
            FilterOperator.Range -> range(x, parameter, state)
            FilterOperator.OutsideRange -> range(x, parameter, state)?.let { "NOT (${it.sql})" withParams it.params }
            else -> unsupported(state.operator)
        }

    private fun comparison(x: String, sign: String, parameter: String, state: FilterState): QueryFragment? =
        valueAt(state, 0)?.let { "$x $sign @$parameter" withParam (parameter to it) }

    private fun range(x: String, parameter: String, state: FilterState): QueryFragment? {
        val from = valueAt(state, 0)
        val to = valueAt(state, 1)
        val min = "${parameter}_min"
        val max = "${parameter}_max"
        return when {
            from != null && to != null -> "$x BETWEEN @$min AND @$max" withParams mapOf(min to from, max to to)
            from != null -> "$x >= @$min" withParam (min to from)
            to != null -> "$x <= @$max" withParam (max to to)
            else -> null
        }
    }

    //--------------------------------------------------------Popup-----------------------------------------------------

    @Composable
    final override fun ValuesField(state: FilterState, onChange: (FilterState) -> Unit) {
        val first = valueAt(state, 0)
        val second = valueAt(state, 1)

        fun change(first: T?, second: T?) =
            onChange(state.copy(values = listOf(first?.let(::format), second?.let(::format))))

        if (state.operator == FilterOperator.Range || state.operator == FilterOperator.OutsideRange) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ValueField(first, ReportTr.Filter.Value.from(), Modifier.weight(1f)) { change(it, second) }
                ValueField(second, ReportTr.Filter.Value.to(), Modifier.weight(1f)) { change(first, it) }
            }
        } else {
            // „Do” zostaje w stanie i wraca po ponownym wyborze zakresu.
            ValueField(first, ReportTr.Filter.Value.single(), Modifier.fillMaxWidth()) { change(it, second) }
        }
    }
}

private val COMPARISONS = listOf(
    FilterOperator.Equals,
    FilterOperator.NotEquals,
    FilterOperator.LessThan,
    FilterOperator.LessOrEqual,
    FilterOperator.GreaterThan,
    FilterOperator.GreaterOrEqual,
    FilterOperator.Range,
    FilterOperator.OutsideRange
)
