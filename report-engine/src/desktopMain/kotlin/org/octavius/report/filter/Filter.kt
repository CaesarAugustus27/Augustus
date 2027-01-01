package org.octavius.report.filter

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.octaviusframework.client.query.QueryFragment
import io.github.octaviusframework.client.query.withParams
import org.octavius.report.localization.ReportTr

/**
 * Filtr kolumny. Typ daje operatory, warunek i pola na wartości, a elementy listy i `NULL` są wspólne.
 * Filtr nie ma stanu, trzyma go [FilterState].
 *
 * @property operators Operatory w kolejności z popupu. Pierwszy jest domyślny.
 * @property perElement Czy kolumna jest tablicą, a warunek dotyczy jej elementów. Popup pyta wtedy, ilu.
 */
abstract class Filter(val operators: List<FilterOperator>, val perElement: Boolean) {

    /** Filtr tablicy takich wartości. */
    abstract fun asList(): Filter

    /**
     * Warunek bez obsługi `NULL`.
     *
     * @param x Wyrażenie SQL: kolumna albo, przy [perElement], element listy.
     * @param parameter Nazwa parametru albo przedrostek, gdy parametrów jest kilka.
     * @return Warunek albo `null`, gdy brakuje wartości.
     */
    protected abstract fun condition(x: String, parameter: String, state: FilterState): QueryFragment?

    /** Pola na wartości i to, co ma tylko ten typ. */
    @Composable
    protected abstract fun ValuesField(state: FilterState, onChange: (FilterState) -> Unit)

    protected open fun operatorLabel(operator: FilterOperator): String = operator.toDisplayString()

    protected fun unsupported(operator: FilterOperator): Nothing =
        throw IllegalArgumentException("${this::class.simpleName} nie ma operatora $operator")

    fun defaultState(): FilterState = FilterState(operators.first())

    //---------------------------------------------------------SQL------------------------------------------------------

    /**
     * Buduje warunek WHERE dla kolumny.
     *
     * @return Warunek albo `null`, gdy filtr niczego nie zawęża.
     */
    fun query(columnName: String, state: FilterState): QueryFragment? {
        val condition = if (perElement) {
            condition("elem", columnName, state)?.let { elementsCondition(columnName, it, state.elements) }
        } else {
            condition(columnName, columnName, state)
        }
        return when (state.nullHandling) {
            NullHandling.Ignore -> condition
            NullHandling.Include -> condition?.let { "(${it.sql}) OR $columnName IS NULL" withParams it.params }
                ?: QueryFragment("$columnName IS NULL")
            NullHandling.Exclude -> condition?.let { "(${it.sql}) AND $columnName IS NOT NULL" withParams it.params }
                ?: QueryFragment("$columnName IS NOT NULL")
        }
    }

    private fun elementsCondition(columnName: String, condition: QueryFragment, elements: ListElements): QueryFragment {
        val rows = "SELECT 1 FROM unnest($columnName) AS elem"
        val sql = when (elements) {
            ListElements.Any -> "EXISTS ($rows WHERE ${condition.sql})"
            ListElements.Every -> "NOT EXISTS ($rows WHERE NOT (${condition.sql}))"
            ListElements.None -> "NOT EXISTS ($rows WHERE ${condition.sql})"
        }
        return sql withParams condition.params
    }

    //--------------------------------------------------------Popup-----------------------------------------------------

    /** Zawartość popupu filtra. Każda zmiana wychodzi jako nowy stan przez [onChange]. */
    @Composable
    fun Popup(state: FilterState, onChange: (FilterState) -> Unit) {
        Column(modifier = Modifier.padding(8.dp)) {
            if (perElement) {
                OptionMenu(ListElements.entries, ListElements::toDisplayString, state.elements) {
                    onChange(state.copy(elements = it))
                }
                FilterSpacer()
            }
            if (operators.size > 1) {
                OptionMenu(operators, ::operatorLabel, state.operator) { onChange(state.copy(operator = it)) }
                FilterSpacer()
            }

            ValuesField(state, onChange)
            FilterSpacer()

            RadioRow(
                title = ReportTr.Filter.Null.values(),
                options = NullHandling.entries,
                label = NullHandling::toDisplayString,
                selected = state.nullHandling,
                onSelect = { onChange(state.copy(nullHandling = it)) }
            )
        }
    }
}
