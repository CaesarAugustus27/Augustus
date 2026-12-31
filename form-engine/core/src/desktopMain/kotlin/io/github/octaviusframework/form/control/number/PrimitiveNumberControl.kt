package io.github.octaviusframework.form.control.number

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import org.octavius.error.rememberSupervisedCoroutineScope
import io.github.octaviusframework.form.control.*
import org.octavius.theme.FormSpacing
import org.octavius.ui.number.NumberField

/**
 * Abstract base class of number controls (Integer, Double, etc.).
 * Connects [NumberField] with the control's state, actions and format errors.
 */
abstract class PrimitiveNumberControl<T : Number>(
    label: String?,
    required: Boolean?,
    dependencies: Map<String, ControlDependency<*>>?,
    actions: List<ControlAction<T>>?
) : Control<T>(
    label,
    required,
    dependencies,
    actions = actions
) {
    /**
     * Parses the text into the target number type. Every concrete implementation provides it.
     * @param text Value of the text field.
     * @return The parsed value, or null on a format error.
     */
    protected abstract fun parseValue(text: String): T?

    @Composable
    override fun Display(controlContext: ControlContext, controlState: ControlState<T>, isRequired: Boolean) {
        val scope = rememberSupervisedCoroutineScope()

        // Invalidating the text from outside also clears the format error - otherwise the user is left with a
        // message about input they no longer see.
        LaunchedEffect(controlState.displayText.value) {
            if (controlState.displayText.value == null) {
                errorManager.setFormatError(controlContext.fullStatePath, null)
            }
        }

        // The text buffer lives in ControlState, not in remember, so that updateControl from outside can
        // invalidate it.
        NumberField(
            value = controlState.value.value,
            text = controlState.displayText,
            parse = ::parseValue,
            onValueChange = { newValue ->
                controlState.value.value = newValue
                executeActions(controlContext, newValue, scope)
            },
            onFormatError = { error -> errorManager.setFormatError(controlContext.fullStatePath, error) },
            modifier = Modifier.fillMaxWidth().padding(
                vertical = FormSpacing.fieldPaddingVertical,
                horizontal = FormSpacing.fieldPaddingHorizontal
            )
        )
    }
}
