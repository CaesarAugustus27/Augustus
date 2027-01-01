package org.octavius.report.filter.type

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.octaviusframework.client.query.QueryFragment
import io.github.octaviusframework.client.query.withParam
import org.octavius.localization.Tr
import org.octavius.report.filter.CheckboxRow
import org.octavius.report.filter.Filter
import org.octavius.report.filter.FilterOperator
import org.octavius.report.filter.FilterState
import org.octavius.report.localization.ReportTr

class StringFilter(isList: Boolean = false) : Filter(
    operators = if (isList) OPERATORS - setOf(FilterOperator.NotContains, FilterOperator.NotEquals) else OPERATORS,
    perElement = isList
) {

    override fun asList(): Filter = StringFilter(isList = true)

    override fun condition(x: String, parameter: String, state: FilterState): QueryFragment? {
        val text = state.values.firstOrNull()?.trim().orEmpty()
        if (text.isEmpty()) return null

        val like = if (state.matchCase) "LIKE" else "ILIKE"
        val escaped = text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        return when (state.operator) {
            FilterOperator.Contains -> "$x $like @$parameter" withParam (parameter to "%$escaped%")
            FilterOperator.NotContains -> "$x NOT $like @$parameter" withParam (parameter to "%$escaped%")
            FilterOperator.StartsWith -> "$x $like @$parameter" withParam (parameter to "$escaped%")
            FilterOperator.EndsWith -> "$x $like @$parameter" withParam (parameter to "%$escaped")
            FilterOperator.Equals -> "$x $like @$parameter" withParam (parameter to escaped)
            FilterOperator.NotEquals -> "$x NOT $like @$parameter" withParam (parameter to escaped)
            else -> unsupported(state.operator)
        }
    }

    @Composable
    override fun ValuesField(state: FilterState, onChange: (FilterState) -> Unit) {
        val text = state.values.firstOrNull().orEmpty()

        OutlinedTextField(
            value = text,
            onValueChange = { onChange(state.copy(values = listOf(it))) },
            label = { Text(ReportTr.Filter.Value.single()) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            trailingIcon = if (text.isNotEmpty()) {
                {
                    IconButton(onClick = { onChange(state.copy(values = emptyList())) }) {
                        Icon(Icons.Default.Clear, Tr.Action.clear())
                    }
                }
            } else null
        )
        CheckboxRow(ReportTr.Filter.matchCase(), state.matchCase) { onChange(state.copy(matchCase = it)) }
    }
}

private val OPERATORS = listOf(
    FilterOperator.Contains,
    FilterOperator.NotContains,
    FilterOperator.StartsWith,
    FilterOperator.EndsWith,
    FilterOperator.Equals,
    FilterOperator.NotEquals
)
