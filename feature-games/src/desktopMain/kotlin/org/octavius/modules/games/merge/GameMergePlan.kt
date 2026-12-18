package org.octavius.modules.games.merge

import io.github.octaviusframework.client.transaction.TransactionPlan

/**
 * Plan scalenia gier [duplicateIds] z grą [keptId]: ich dane przechodzą na nią, a one znikają.
 *
 * Appid i kategorie się sumują. Seria, czas gry, oceny i postacie przechodzą tylko wtedy, gdy zostająca gra
 * ich nie ma, więc przy kilku duplikatach decyduje pierwszy, który je ma. Jej status ustępuje statusowi duplikatu,
 * gdy jest w koszu albo czeka na zagranie, a duplikat jest dalej. Dzięki temu czas gry i oceny nie trafią na grę
 * w koszu.
 */
fun planGameMerge(keptId: Int, duplicateIds: List<Int>): TransactionPlan = TransactionPlan().apply {
    duplicateIds.forEach { mergeDuplicate(keptId, it) }
}

private fun TransactionPlan.mergeDuplicate(keptId: Int, duplicateId: Int) {
    val ids = mapOf("kept_id" to keptId, "duplicate_id" to duplicateId)

    update("games.games kept")
        .setExpression("series", "COALESCE(kept.series, duplicate.series)")
        .setExpression(
            "status",
            """CASE
                WHEN kept.status = 'TRASH' OR (kept.status = 'TO_PLAY' AND duplicate.status <> 'TRASH')
                    THEN duplicate.status
                ELSE kept.status
            END"""
        )
        .from("games.games duplicate")
        .where("kept.id = @kept_id AND duplicate.id = @duplicate_id")
        .asStep().executeUpdate(ids)

    update("games.game_external_ids")
        .setExpression("game_id", "@kept_id")
        .where("game_id = @duplicate_id")
        .asStep().executeUpdate(ids)

    insertInto("games.categories_to_games")
        .columns("category_id", "game_id")
        .fromSelect("SELECT category_id, @kept_id FROM games.categories_to_games WHERE game_id = @duplicate_id")
        .onConflict { doNothing() }
        .asStep().executeUpdate(ids)

    listOf("games.play_time", "games.ratings", "games.characters").forEach { table ->
        update(table)
            .setExpression("game_id", "@kept_id")
            .where("game_id = @duplicate_id AND NOT EXISTS (SELECT 1 FROM $table WHERE game_id = @kept_id)")
            .asStep().executeUpdate(ids)
    }

    // Czego zostająca gra nie przejęła, znika razem z duplikatem przez CASCADE
    deleteFrom("games.games")
        .where("id = @duplicate_id")
        .asStep().executeUpdate("duplicate_id" to duplicateId)
}
