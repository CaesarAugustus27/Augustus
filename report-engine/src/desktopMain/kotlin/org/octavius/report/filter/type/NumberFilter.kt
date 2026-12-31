package org.octavius.report.filter.type

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import org.octavius.ui.number.NumberField

class NumberFilter<T : Number>(
    isList: Boolean,
    private val valueParser: (String) -> T?
) : ComparisonFilter<T>(isList) {

    override fun parse(text: String): T? = valueParser(text)

    override fun format(value: T): String = value.toString()

    @Composable
    override fun ValueField(value: T?, label: String, modifier: Modifier, onValueChange: (T?) -> Unit) {
        val text = remember { mutableStateOf<String?>(null) }
        var formatError by remember { mutableStateOf<String?>(null) }

        NumberField(
            value = value,
            text = text,
            parse = valueParser,
            onValueChange = onValueChange,
            onFormatError = { formatError = it },
            modifier = modifier,
            label = label,
            error = formatError,
            clearable = true
        )
    }
}
