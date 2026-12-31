package org.octavius.ui.number

import java.math.BigDecimal

/**
 * Odczyt liczb z tekstu wpisanego przez użytkownika. Każda funkcja oddaje `null`, gdy tekst nie jest liczbą danego
 * typu. W ułamkach separatorem może być kropka albo przecinek.
 */
object NumberParser {
    fun integer(text: String): Int? = text.toIntOrNull()

    fun long(text: String): Long? = text.toLongOrNull()

    fun double(text: String): Double? = text.replace(",", ".").toDoubleOrNull()?.takeIf { it.isFinite() }

    fun bigDecimal(text: String): BigDecimal? = text.replace(",", ".").toBigDecimalOrNull()
}
