package org.octavius.report.filter.type

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import org.octavius.report.filter.Filter
import org.octavius.report.filter.FilterOperator
import org.octavius.report.localization.ReportTr
import org.octavius.ui.datetime.DateTimePickerDialog
import org.octavius.ui.datetime.PickerTextField
import org.octavius.util.DateTimeAdapter

class DateTimeFilter<T : Any>(
    private val adapter: DateTimeAdapter<T>,
    isList: Boolean = false
) : ComparisonFilter<T>(isList) {

    override fun asList(): Filter = DateTimeFilter(adapter, isList = true)

    override fun parse(text: String): T? = try {
        adapter.deserialize(text)
    } catch (_: IllegalArgumentException) {
        null
    }

    override fun format(value: T): String = adapter.serialize(value)

    override fun operatorLabel(operator: FilterOperator): String = when (operator) {
        FilterOperator.LessThan -> ReportTr.Filter.Datetime.before()
        FilterOperator.LessOrEqual -> ReportTr.Filter.Datetime.beforeOrEqual()
        FilterOperator.GreaterThan -> ReportTr.Filter.Datetime.after()
        FilterOperator.GreaterOrEqual -> ReportTr.Filter.Datetime.afterOrEqual()
        else -> super.operatorLabel(operator)
    }

    @Composable
    override fun ValueField(value: T?, label: String, modifier: Modifier, onValueChange: (T?) -> Unit) {
        var showDialog by remember { mutableStateOf(false) }

        PickerTextField(
            value = adapter.format(value),
            onClick = { showDialog = true },
            modifier = modifier,
            label = label,
            onClear = { onValueChange(null) }
        )

        if (showDialog) {
            DateTimePickerDialog(
                adapter = adapter,
                initialValue = value,
                onDismiss = { showDialog = false },
                onConfirm = {
                    showDialog = false
                    onValueChange(it)
                }
            )
        }
    }
}
