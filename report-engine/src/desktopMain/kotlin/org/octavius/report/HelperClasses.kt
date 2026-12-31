package org.octavius.report

import androidx.compose.ui.unit.Dp
import io.github.octaviusframework.driver.exception.OctaviusException


data class ReportPaginationState(
    val currentPage: Long = 0,
    val totalPages: Long = 1,
    val totalItems: Long = 0,
    val pageSize: Long = 50
) {
    fun resetPage(): ReportPaginationState = this.copy(currentPage = 0)
}

/**
 * Reprezentuje szerokość kolumny w raporcie.
 * Może być stała (w Dp) lub elastyczna (jako waga w RowScope).
 */
sealed class ColumnWidth {
    /**
     * Stała szerokość kolumny, zdefiniowana w Dp.
     * Używana dla kolumn z UI, jak przyciski akcji.
     */
    data class Fixed(val width: Dp) : ColumnWidth()

    /**
     * Elastyczna szerokość kolumny, zdefiniowana jako waga.
     * Kolumna zajmie przestrzeń proporcjonalną do swojej wagi.
     * Używana dla kolumn z danymi.
     */
    data class Flexible(val weight: Float) : ColumnWidth()
}

sealed class ReportDataResult {
    /** Sukces - zawiera dane i stan paginacji */
    data class Success(
        val data: List<Map<String, Any?>>,
        val paginationState: ReportPaginationState
    ) : ReportDataResult()

    /** Porażka - zawiera błąd */
    data class Failure(val error: OctaviusException) : ReportDataResult()
}