package org.octavius.report.filter

import io.github.octaviusframework.annotation.PgCompositeType
import io.github.octaviusframework.annotation.PgEnumType
import org.octavius.domain.EnumWithFormatter
import org.octavius.report.localization.ReportTr

/**
 * To, co wybrano w popupie filtra, w jednym kształcie dla wszystkich typów kolumn. Tak samo leży w zapisanym układzie.
 *
 * @property values Wartości jako tekst, który czyta filtr typu. Przy zakresie to „od” i „do”, a `null` znaczy brak
 *   końca.
 * @property elements Ilu elementów listy dotyczy warunek. Liczy się tylko przy [Filter.perElement].
 * @property matchCase Czy filtr tekstu rozróżnia wielkość liter.
 */
@PgCompositeType
data class FilterState(
    val operator: FilterOperator,
    val values: List<String?> = emptyList(),
    val elements: ListElements = ListElements.Any,
    val matchCase: Boolean = false,
    val nullHandling: NullHandling = NullHandling.Ignore
)

@PgEnumType
enum class ListElements : EnumWithFormatter<ListElements> {
    Any,
    Every,
    None;

    override fun toDisplayString(): String = when (this) {
        Any -> ReportTr.Filter.Elements.any()
        Every -> ReportTr.Filter.Elements.every()
        None -> ReportTr.Filter.Elements.none()
    }
}

@PgEnumType
enum class NullHandling : EnumWithFormatter<NullHandling> {
    Ignore,      // Bez warunku na null
    Include,     // Dołącz wartości null, a bez wartości filtra pokaż tylko je
    Exclude;     // Wyklucz wartości null

    override fun toDisplayString(): String = when (this) {
        Ignore -> ReportTr.Filter.Null.ignore()
        Include -> ReportTr.Filter.Null.include()
        Exclude -> ReportTr.Filter.Null.exclude()
    }
}
