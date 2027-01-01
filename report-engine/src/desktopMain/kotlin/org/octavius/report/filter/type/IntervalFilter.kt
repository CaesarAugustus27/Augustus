package org.octavius.report.filter.type

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import org.octavius.report.filter.Filter
import org.octavius.ui.datetime.IntervalPickerDialog
import org.octavius.ui.datetime.PickerTextField
import kotlin.time.Duration

class IntervalFilter(isList: Boolean = false) : ComparisonFilter<Duration>(isList) {

    override fun asList(): Filter = IntervalFilter(isList = true)

    override fun parse(text: String): Duration? = Duration.parseOrNull(text)

    override fun format(value: Duration): String = value.toString()

    @Composable
    override fun ValueField(
        value: Duration?,
        label: String,
        modifier: Modifier,
        onValueChange: (Duration?) -> Unit
    ) {
        var showDialog by remember { mutableStateOf(false) }

        PickerTextField(
            value = value?.let(::hoursMinutesSeconds).orEmpty(),
            onClick = { showDialog = true },
            modifier = modifier,
            label = label,
            onClear = { onValueChange(null) }
        )

        if (showDialog) {
            IntervalPickerDialog(
                initialValue = value,
                onDismiss = { showDialog = false },
                onConfirm = {
                    showDialog = false
                    onValueChange(it)
                }
            )
        }
    }

    private fun hoursMinutesSeconds(duration: Duration): String =
        duration.toComponents { hours, minutes, seconds, _ -> String.format("%02d:%02d:%02d", hours, minutes, seconds) }
}
