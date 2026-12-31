package org.octavius.ui.number

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import org.octavius.localization.Tr

/**
 * Pole do wpisywania liczby, wspólne dla formularzy i filtrów raportu.
 *
 * Tekst, którego nie da się odczytać jako liczby, zostaje w polu, a [value] się nie zmienia.
 *
 * @param value Aktualna liczba.
 * @param text Tekst wpisany przez użytkownika, osobno od [value], bo ani „1.”, ani „007” nie wracają z `toString()`
 *   liczby. `null` znaczy, że pole pokazuje [value].
 * @param parse Odczyt liczby z tekstu, zwykle z [NumberParser].
 * @param onValueChange Wywoływane, gdy liczba się zmieniła. Puste pole to `null`.
 * @param onFormatError Wywoływane po każdej zmianie tekstu z komunikatem błędu albo z `null`, gdy tekst jest poprawny.
 * @param error Komunikat pokazywany pod polem.
 * @param clearable Czy niepuste pole ma przycisk czyszczenia.
 */
@Composable
fun <T : Number> NumberField(
    value: T?,
    text: MutableState<String?>,
    parse: (String) -> T?,
    onValueChange: (T?) -> Unit,
    onFormatError: (String?) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    error: String? = null,
    clearable: Boolean = false
) {
    val shownText = text.value ?: value?.toString().orEmpty()

    fun edit(newText: String) {
        text.value = newText
        val parsed = if (newText.isEmpty()) null else parse(newText)
        val isValid = newText.isEmpty() || parsed != null
        if (isValid && parsed != value) onValueChange(parsed)
        onFormatError(if (isValid) null else Tr.Number.invalidFormat())
    }

    OutlinedTextField(
        value = shownText,
        onValueChange = ::edit,
        modifier = modifier,
        label = label?.let { { Text(it) } },
        trailingIcon = if (clearable && shownText.isNotEmpty()) {
            {
                IconButton(onClick = { edit("") }) {
                    Icon(Icons.Default.Clear, Tr.Action.clear())
                }
            }
        } else null,
        supportingText = error?.let { { Text(it) } },
        isError = error != null,
        singleLine = true
    )
}
