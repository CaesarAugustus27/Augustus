package org.octavius.dialog

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.octaviusframework.driver.exception.OctaviusException
import org.octavius.localization.Tr

/**
 * Uniwersalna konfiguracja dialogu.
 *
 * @param title Tytuł dialogu.
 * @param text Treść wiadomości w dialogu.
 * @param confirmButtonText Tekst na przycisku potwierdzającym (jeśli `null`, brak przycisku).
 * @param onConfirm Lambda, która zostanie wykonana po kliknięciu "Potwierdź" (jeśli `confirmButtonText` nie jest `null`).
 * @param dismissButtonText Tekst na przycisku odrzucającym (jeśli `null`, brak przycisku).
 * @param onDismiss Lambda, która zostanie wykonana po kliknięciu "Anuluj" lub zamknięciu dialogu.
 * @param titleColor Kolor tytułu (opcjonalny).
 * @param textColor Kolor tekstu (opcjonalny).
 * @param content Własna treść pod tekstem (opcjonalna).
 */
data class DialogConfig(
    val title: String,
    val text: String,
    val confirmButtonText: String? = Tr.Action.confirm(),
    val onConfirm: (() -> Unit)? = null,
    val dismissButtonText: String? = Tr.Action.cancel(),
    val onDismiss: () -> Unit,
    val titleColor: Color? = null,
    val textColor: Color? = null,
    val content: (@Composable () -> Unit)? = null
)

/**
 * Wyświetla dialog błędu z podanym tytułem i wiadomością.
 */
fun ErrorDialogConfig(title: String, message: String): DialogConfig {
    return DialogConfig(title,
        message,
        null,
        dismissButtonText = Tr.Error.Dialog.dismiss(),
        onDismiss = { GlobalDialogManager.dismiss() }
    )
}

/**
 * Wyświetla dialog błędu na podstawie wyjątku. Wyjątek z bazy danych dostaje tytuł błędu bazy.
 */
fun ErrorDialogConfig(error: Throwable): DialogConfig {
    val title = if (error is OctaviusException) Tr.Error.Database.title() else Tr.Dialog.error()
    return DialogConfig(title,
        error.toString(),
        null,
        dismissButtonText = Tr.Error.Dialog.dismiss(),
        onDismiss = { GlobalDialogManager.dismiss() }
    )
}

