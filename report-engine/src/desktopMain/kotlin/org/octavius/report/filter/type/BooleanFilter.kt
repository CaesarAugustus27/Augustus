package org.octavius.report.filter.type

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.github.octaviusframework.client.query.QueryFragment
import io.github.octaviusframework.client.query.withParam
import org.octavius.report.filter.Filter
import org.octavius.report.filter.FilterOperator
import org.octavius.report.filter.FilterState
import org.octavius.report.localization.ReportTr

class BooleanFilter(
    private val trueText: String,
    private val falseText: String,
    isList: Boolean = false
) : Filter(operators = listOf(FilterOperator.Equals), perElement = isList) {

    override fun asList(): Filter = BooleanFilter(trueText, falseText, isList = true)

    private fun selected(state: FilterState): Boolean? = state.values.firstOrNull()?.toBooleanStrictOrNull()

    override fun condition(x: String, parameter: String, state: FilterState): QueryFragment? =
        selected(state)?.let { "$x = @$parameter" withParam (parameter to it) }

    @Composable
    override fun ValuesField(state: FilterState, onChange: (FilterState) -> Unit) {
        val selected = selected(state)
        fun select(value: Boolean?) = onChange(state.copy(values = listOf(value?.toString())))

        Text(
            text = ReportTr.Filter.Boolean.filterByValue(),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ValueChip(trueText, Icons.Default.Check, selected == true) { select(if (it) true else null) }
            ValueChip(falseText, Icons.Default.Close, selected == false) { select(if (it) false else null) }
        }
    }

    @Composable
    private fun ValueChip(text: String, icon: ImageVector, selected: Boolean, onSelectedChange: (Boolean) -> Unit) {
        FilterChip(
            selected = selected,
            onClick = { onSelectedChange(!selected) },
            label = { Text(text) },
            leadingIcon = if (selected) {
                { Icon(icon, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
            } else null
        )
    }
}
