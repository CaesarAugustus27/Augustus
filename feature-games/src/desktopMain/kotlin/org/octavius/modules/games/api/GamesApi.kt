package org.octavius.modules.games.api

import io.github.octaviusframework.client.DataResult
import io.github.octaviusframework.client.OctaviusClient
import io.github.octaviusframework.client.dbResult
import io.github.octaviusframework.driver.type.PgStandardType
import io.github.octaviusframework.driver.type.withPgType
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.octavius.contract.ApiModule
import org.octavius.domain.game.GameStatus
import org.octavius.modules.games.model.SteamIgnore
import org.octavius.modules.games.model.SteamIgnoreResponse

/**
 * Endpointy modułu gier dla wtyczki przeglądarki.
 */
class GamesApi : ApiModule, KoinComponent {
    private val db: OctaviusClient by inject()

    override fun installRoutes(routing: Routing) {
        routing.route("/api/games") {
            // Gry zignorowane na SteamDB albo w sklepie Steama, podsłuchane przez wtyczkę
            mirrorSteamIgnore()
        }
    }

    /**
     * Definiuje endpoint: POST /api/games/steam/ignore
     * Powtarza w bazie zignorowanie gry na Steamie: grę znajdujemy po appid, a bez appid - po nazwie.
     * Nie przełącza aplikacji na formularz, bo ignorowań przychodzi po kilkanaście naraz.
     */
    private fun Route.mirrorSteamIgnore() {
        post("/steam/ignore") {
            val ignore = call.receive<SteamIgnore>()
            // Steam dokleja do nazw ™, ® i emoji, a w bazie prawie ich nie ma, więc nowa gra dostaje nazwę bez
            // nich. Emoji bywają sekwencjami, stąd też selektor wariantu i łącznik.
            val name = ignore.name.replace(Regex("[\\p{So}\\uFE0F\\u200D]"), "").replace(Regex("\\s+"), " ").trim()
            val params = mapOf(
                "appId" to ignore.appId.toString(),
                "name" to name,
                "tags" to ignore.tags.withPgType(PgStandardType.TEXT_ARRAY),
                "contentDescriptors" to ignore.contentDescriptors.withPgType(PgStandardType.INT4_ARRAY)
            )

            val response = when (val result = dbResult { db.rawQuery(STEAM_IGNORE_SQL).fetchRowStrict(params) }) {
                is DataResult.Failure -> SteamIgnoreResponse(false, "Błąd bazy: ${result.error.message}")
                is DataResult.Success -> {
                    val row = result.value
                    val outcome: String = row["result"]
                    val gameName: String = row["name"]
                    val previous: GameStatus? = row["previous_status"]
                    val trash = GameStatus.Trash.toDisplayString()
                    val categories: List<String>? = row["added_categories"]
                    val categoriesNote = categories?.joinToString(", ", prefix = " + ").orEmpty()
                    when (outcome) {
                        "CREATED" -> SteamIgnoreResponse(true, "Dodano „$gameName”: $trash$categoriesNote")
                        "AMBIGUOUS" -> {
                            val candidates: List<String> = row["candidates"]
                            SteamIgnoreResponse(false, "Nie zapisano, „$gameName” pasuje do: ${candidates.joinToString(", ") { "„$it”" }}")
                        }
                        // KNOWN albo LINKED, więc gra była już w bazie
                        else -> {
                            val linked = if (outcome == "LINKED") "Podpięto appid, " else ""
                            val change = if (previous == GameStatus.Trash) "już $trash" else "${previous?.toDisplayString()} → $trash"
                            SteamIgnoreResponse(true, "$linked„$gameName”: $change$categoriesNote")
                        }
                    }
                }
            }
            call.respond(response)
        }
    }
}

/**
 * Całe zignorowanie w jednej instrukcji, więc bez osobnej transakcji. Kolejność decyzji jak przy
 * przeniesieniach na NovelUpdates:
 *
 * - appid już jest w bazie: tylko zmiana statusu,
 * - bez appid dokładnie jedna gra o tej nazwie: podpięcie appid i zmiana statusu. Nazwy porównujemy po
 *   samych literach i cyfrach, bez wielkości liter, bo Steam i baza różnią się interpunkcją, znakami
 *   ™ ® ©, emoji i apostrofami („Watch_Dogs® 2” to „Watch Dogs 2”). Nazwa gry jest unikalna, więc ta
 *   sama nazwa to ta sama gra, także gdy ma już inny appid (np. wydanie pod nowym appid),
 * - bez gry o tej nazwie dokładnie jedna o tej samej nazwie bez dopisku wydania (`games.name_without_edition`),
 *   i to już w koszu: podpięcie appid. Gra poza koszem zostaje nietknięta, bo zignorowane wydanie nie może
 *   skasować jej czasu gry i ocen,
 * - nic nie pasuje: nowa gra z appid,
 * - kilka gier o tej nazwie (duplikaty różniące się interpunkcją) jest niejednoznaczne i nic nie zapisuje.
 *
 * TRASH nie ma czasu gry ani ocen, więc znikają one tak samo jak przy zmianie statusu w formularzu -
 * inaczej taka gra liczyłaby się w statystykach najczęściej granych i najwyżej ocenianych.
 *
 * Gra dostaje każdą kategorię, która ma jeden z jej deskryptorów treści albo tagów Steama (tagi bez wielkości
 * liter). Kategorii już przypisanych nic nie zdejmuje, a reszta tagów i deskryptorów przepada.
 */
private const val STEAM_IGNORE_SQL = """
WITH known AS (
    SELECT game_id
    FROM games.game_external_ids
    WHERE site = 'STEAM'
      AND external_id = @appId
),
     same_name AS (
         SELECT g.id, g.name
         FROM games.games g
         WHERE lower(regexp_replace(g.name, '[^[:alnum:]]+', '', 'g')) = lower(regexp_replace(@name, '[^[:alnum:]]+', '', 'g'))
           AND NOT EXISTS (SELECT 1 FROM known)
     ),
     other_editions AS (
         SELECT g.id, g.name, g.status
         FROM games.games g
         WHERE games.name_without_edition(g.name) = games.name_without_edition(@name)
           AND NOT EXISTS (SELECT 1 FROM known)
           AND NOT EXISTS (SELECT 1 FROM same_name)
     ),
     candidates AS (
         SELECT id, name
         FROM same_name
         UNION ALL
         SELECT id, name
         FROM other_editions
         WHERE status = 'TRASH'
           AND (SELECT count(*) FROM other_editions) = 1
     ),
     decision AS (
         SELECT CASE
                    WHEN EXISTS (SELECT 1 FROM known) THEN 'KNOWN'
                    WHEN NOT EXISTS (SELECT 1 FROM candidates) THEN 'CREATED'
                    WHEN (SELECT count(*) FROM candidates) = 1 THEN 'LINKED'
                    ELSE 'AMBIGUOUS'
                    END AS result
     ),
     existing AS (
         SELECT g.id, g.name, g.status
         FROM games.games g
         WHERE g.id IN (SELECT game_id FROM known)
            OR (g.id IN (SELECT id FROM candidates) AND (SELECT result FROM decision) = 'LINKED')
     ),
     new_game AS (
         INSERT INTO games.games (name, status)
             SELECT @name, 'TRASH'::games.game_status
             FROM decision
             WHERE result = 'CREATED'
             RETURNING id
     ),
     new_app AS (
         INSERT INTO games.game_external_ids (game_id, site, external_id)
             SELECT id, 'STEAM'::games.source_site, @appId
             FROM new_game
             UNION ALL
             SELECT id, 'STEAM', @appId
             FROM existing
             WHERE (SELECT result FROM decision) = 'LINKED'
     ),
     updated_status AS (
         UPDATE games.games
             SET status = 'TRASH'
             WHERE id IN (SELECT id FROM existing)
               AND status <> 'TRASH'
     ),
     deleted_play_time AS (
         DELETE FROM games.play_time
             WHERE game_id IN (SELECT id FROM existing)
     ),
     deleted_ratings AS (
         DELETE FROM games.ratings
             WHERE game_id IN (SELECT id FROM existing)
     ),
     steam_categories AS (
         SELECT c.id, c.name
         FROM games.categories c
         WHERE c.steam_content_descriptors && @contentDescriptors
            OR EXISTS (SELECT 1
                       FROM unnest(c.steam_tags) category_tag
                                JOIN unnest(@tags) game_tag ON lower(game_tag) = lower(category_tag))
     ),
     added_categories AS (
         INSERT INTO games.categories_to_games (category_id, game_id)
             SELECT c.id, g.id
             FROM steam_categories c
                      CROSS JOIN (SELECT id FROM new_game UNION ALL SELECT id FROM existing) g
             ON CONFLICT DO NOTHING
             RETURNING category_id
     )
SELECT d.result,
       coalesce(e.name, @name)                                AS name,
       e.status                                               AS previous_status,
       (SELECT array_agg(name ORDER BY name) FROM candidates) AS candidates,
       (SELECT array_agg(name ORDER BY name)
        FROM steam_categories
        WHERE id IN (SELECT category_id FROM added_categories)) AS added_categories
FROM decision d
         LEFT JOIN existing e ON true
"""
