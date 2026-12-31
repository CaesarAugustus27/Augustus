package io.github.octaviusframework.form.control.number

import io.github.octaviusframework.form.control.ControlAction
import io.github.octaviusframework.form.control.ControlContext
import io.github.octaviusframework.form.control.ControlDependency
import org.octavius.ui.number.NumberParser
import java.math.BigDecimal

/**
 * A control for entering high-precision numbers (BigDecimal).
 * Extends PrimitiveNumberControl with parsing for BigDecimal.
 */
class BigDecimalControl(
    label: String?,
    required: Boolean? = false,
    dependencies: Map<String, ControlDependency<*>>? = null,
    private val validationOptions: BigDecimalValidation? = null,
    actions: List<ControlAction<BigDecimal>>? = null
) : PrimitiveNumberControl<BigDecimal>(
    label,
    required,
    dependencies,
    actions = actions
) {
    override fun validationErrors(controlContext: ControlContext, value: BigDecimal) = validationOptions?.errors(value).orEmpty()

    override fun acceptsValue(value: Any) = value is BigDecimal

    override fun parseValue(text: String) = NumberParser.bigDecimal(text)
}