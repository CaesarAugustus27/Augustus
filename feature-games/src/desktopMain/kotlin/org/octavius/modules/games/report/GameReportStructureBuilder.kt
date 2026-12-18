package org.octavius.modules.games.report

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import io.github.octaviusframework.client.query.QueryFragment
import io.github.octaviusframework.driver.concurrent.OctaviusDispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.octavius.domain.game.GameStatus
import org.octavius.modules.games.form.assignseries.ui.AssignSeriesScreen
import org.octavius.modules.games.form.game.ui.GameFormScreen
import org.octavius.modules.games.form.series.ui.GameSeriesFormScreen
import org.octavius.modules.games.localization.GamesTr
import org.octavius.modules.games.merge.planGameMerge
import org.octavius.modules.games.merge.showGameMergeDialog
import org.octavius.navigation.AppRouter
import org.octavius.report.ReportEvent
import org.octavius.report.ReportMainAction
import org.octavius.report.ReportRowAction
import org.octavius.report.ReportSelectionAction
import org.octavius.report.column.ReportColumn
import org.octavius.report.column.type.EnumColumn
import org.octavius.report.column.type.InstantColumn
import org.octavius.report.column.type.StringColumn
import org.octavius.report.column.type.asList
import org.octavius.report.component.ReportStructureBuilder
import io.github.octaviusframework.client.query.withParam
import org.octavius.report.localization.ReportTr

class GameReportStructureBuilder(
    private val categoryId: Int? = null,
    private val seriesId: Int? = null
) : ReportStructureBuilder() {

    override fun getReportName(): String = "games"

    override fun buildQuery(): QueryFragment {
        val query = db.select(
            "games.id",
            "games.name AS game_name",
            "series.name AS series_name",
            "games.status",
            "games.created_at",
            "games.updated_at",
            """COALESCE(
                (SELECT array_agg(c.name ORDER BY c.name)
                 FROM games.categories_to_games ctg
                 JOIN games.categories c ON c.id = ctg.category_id
                 WHERE ctg.game_id = games.id),
                ARRAY[]::text[]
            ) AS categories"""
        ).from("games LEFT JOIN series ON series.id = games.series")

        return when {
            categoryId != null -> {
                query.where("EXISTS (SELECT 1 FROM games.categories_to_games ctg WHERE ctg.game_id = games.id AND ctg.category_id = @categoryId)")
                    .toSql() withParam ("categoryId" to categoryId)
            }

            seriesId != null -> {
                query.where("games.series = @seriesId").toSql() withParam ("seriesId" to seriesId)
            }

            else -> {
                QueryFragment(query.toSql())
            }
        }
    }

    override fun buildColumns(): Map<String, ReportColumn> = mapOf(
        "game_name" to StringColumn(GamesTr.General.gameName()),
        "series_name" to StringColumn(GamesTr.General.series()),
        "status" to EnumColumn(
            GamesTr.General.status(), enumClass = GameStatus::class
        ),
        "categories" to StringColumn(GamesTr.Form.category(2)).asList(),
        "created_at" to InstantColumn(GamesTr.Report.createdAt()),
        "updated_at" to InstantColumn(GamesTr.Report.updatedAt()),
    )

    override fun buildDefaultRowAction(): ReportRowAction = ReportRowAction(
        ReportTr.Report.Actions.edit()
    ) {
        val id = rowData["id"] as? Int
        if (id != null) {
            AppRouter.navigateTo(
                GameFormScreen.create(
                    entityId = id
                )
            )
        }
    }


    override fun buildSelectionActions(): List<ReportSelectionAction> = listOf(
        ReportSelectionAction(GamesTr.AssignSeries.action(), Icons.Default.Bookmark) {
            AppRouter.navigateTo(
                AssignSeriesScreen.create(rows.map { it["id"] as Int }) {
                    onEvent(ReportEvent.SelectionChanged(emptyMap()))
                }
            )
        },
        ReportSelectionAction(GamesTr.Merge.action(), Icons.AutoMirrored.Filled.CallMerge, minRows = 2) {
            showGameMergeDialog(rows) { keptId ->
                coroutineScope.launch {
                    val duplicateIds = rows.map { it["id"] as Int } - keptId
                    withContext(OctaviusDispatchers.Virtual) {
                        db.executeTransactionPlan(planGameMerge(keptId, duplicateIds))
                    }
                    finish()
                }
            }
        }
    )

    override fun buildMainActions(): List<ReportMainAction> = listOf(
        ReportMainAction(GamesTr.Report.newGame(), Icons.Default.Add) {
            AppRouter.navigateTo(
                GameFormScreen.create()
            )
        },
        ReportMainAction(GamesTr.Report.newSeries(), Icons.Default.Add) {
            AppRouter.navigateTo(
                GameSeriesFormScreen.create()
            )
        })
}