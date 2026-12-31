package org.octavius.report.filter

import io.github.octaviusframework.annotation.PgEnumType
import org.octavius.domain.EnumWithFormatter
import org.octavius.report.localization.ReportTr

/** Operator wybrany w popupie. Co znaczy dla wartości kolumny, decyduje filtr typu. */
@PgEnumType
enum class FilterOperator : EnumWithFormatter<FilterOperator> {
    Equals,
    NotEquals,
    LessThan,
    LessOrEqual,
    GreaterThan,
    GreaterOrEqual,
    Range,
    OutsideRange,
    Contains,
    NotContains,
    StartsWith,
    EndsWith,
    OneOf,
    NoneOf,
    HasAny,
    HasAll,
    HasOnly,
    HasNone;

    override fun toDisplayString(): String = when (this) {
        Equals -> ReportTr.Filter.Operator.equals()
        NotEquals -> ReportTr.Filter.Operator.notEquals()
        LessThan -> ReportTr.Filter.Operator.lessThan()
        LessOrEqual -> ReportTr.Filter.Operator.lessOrEqual()
        GreaterThan -> ReportTr.Filter.Operator.greaterThan()
        GreaterOrEqual -> ReportTr.Filter.Operator.greaterOrEqual()
        Range -> ReportTr.Filter.Operator.range()
        OutsideRange -> ReportTr.Filter.Operator.outsideRange()
        Contains -> ReportTr.Filter.Operator.contains()
        NotContains -> ReportTr.Filter.Operator.notContains()
        StartsWith -> ReportTr.Filter.Operator.startsWith()
        EndsWith -> ReportTr.Filter.Operator.endsWith()
        OneOf -> ReportTr.Filter.Operator.oneOf()
        NoneOf -> ReportTr.Filter.Operator.noneOf()
        HasAny -> ReportTr.Filter.Operator.hasAny()
        HasAll -> ReportTr.Filter.Operator.hasAll()
        HasOnly -> ReportTr.Filter.Operator.hasOnly()
        HasNone -> ReportTr.Filter.Operator.hasNone()
    }
}
