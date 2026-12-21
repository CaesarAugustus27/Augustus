package org.octavius.modules.games.api

import io.github.octaviusframework.client.DataResult
import io.github.octaviusframework.client.OctaviusClient
import io.github.octaviusframework.client.dbResult
import io.github.octaviusframework.driver.exception.ConstraintViolationException
import io.github.octaviusframework.driver.type.PgStandardType
import io.github.octaviusframework.driver.type.withPgType
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.octavius.contract.ApiModule
import org.octavius.domain.game.GameStatus
import org.octavius.modules.games.GamesFeature
import org.octavius.modules.games.model.GameOpenRequest
import org.octavius.modules.games.model.SteamGame
import org.octavius.modules.games.model.SteamGameCheckResponse
import org.octavius.modules.games.model.SteamGameMatch
import org.octavius.modules.games.model.SteamIgnoreResponse
import org.octavius.modules.games.model.SteamLinkRequest
import org.octavius.modules.games.model.SteamLinkResponse
import org.octavius.navigation.NavigationEvent
import org.octavius.navigation.NavigationEventBus

/**
 * Endpointy modułu gier dla wtyczki przeglądarki.
 */
class GamesApi : ApiModule, KoinComponent {
    private val db: OctaviusClient by inject()

    override fun installRoutes(routing: Routing) {
        routing.route("/api/games") {
            // Gry zignorowane na SteamDB albo w sklepie Steama, podsłuchane przez wtyczkę
            mirrorSteamIgnore()
            // Gry zignorowane w sklepie Steama jako zagrane gdzie indziej, też podsłuchane
            linkPlayedElsewhere()

            // Popup na stronie gry w sklepie Steama i na SteamDB
            checkSteamGame()
            linkSteamGame()
            addSteamGame()
            openGame()
        }
    }

    /**
     * Definiuje endpoint: POST /api/games/steam/ignore
     * Powtarza w bazie zignorowanie gry na Steamie: grę znajdujemy po appid, a bez appid - po nazwie.
     * Nie przełącza aplikacji na formularz, bo ignorowań przychodzi po kilkanaście naraz.
     */
    private fun Route.mirrorSteamIgnore() {
        post("/steam/ignore") {
            val ignore = call.receive<SteamGame>()
            val name = withoutSteamDecorations(ignore.name)
            val params = steamParams(ignore, name)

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

    /**
     * Definiuje endpoint: POST /api/games/steam/played-elsewhere
     * Gra zignorowana w sklepie jako zagrana gdzie indziej jest już w bazie z własnym statusem, więc dostaje sam
     * appid, dopasowana jak w [checkSteamGame], i tylko wtedy, gdy pasuje dokładnie jedna gra. Statusu, czasu gry
     * ani ocen nic nie zmienia, a gry, której nie ma, nie dodaje, bo nie wiadomo, czy przeszła ją do końca.
     */
    private fun Route.linkPlayedElsewhere() {
        post("/steam/played-elsewhere") {
            val ignore = call.receive<SteamGame>()
            val name = withoutSteamDecorations(ignore.name)
            val result = dbResult {
                db.transaction {
                    val matches = steamMatches(ignore.appId, name)
                    val candidates = matches.filterNot { it.linked }
                    when {
                        matches.any { it.linked } -> SteamIgnoreResponse(true, "„${matches.first().name}”: appid już podpięty")
                        candidates.size == 1 -> {
                            val game = candidates.single()
                            insertAppId(ignore.appId, game.gameId)
                            SteamIgnoreResponse(true, "Podpięto appid, „${game.name}”: ${game.status.toDisplayString()}")
                        }
                        candidates.isEmpty() -> SteamIgnoreResponse(false, "„$name” nie ma w bazie, nic nie zapisano")
                        else -> SteamIgnoreResponse(false, "Nie zapisano, „$name” pasuje do: ${candidates.joinToString(", ") { "„${it.name}”" }}")
                    }
                }
            }
            val response = when (result) {
                is DataResult.Failure -> SteamIgnoreResponse(false, "Błąd bazy: ${result.error.message}")
                is DataResult.Success -> result.value
            }
            call.respond(response)
        }
    }

    /**
     * Definiuje endpoint: POST /api/games/steam/check
     * Gra z bazy, do której appid jest już podpięty, a bez niej gry, które pasują nazwą: najpierw ta sama nazwa, a
     * gdy takiej nie ma, ta sama nazwa bez dopisku wydania. Nazwy porównujemy jak przy ignorowaniu.
     */
    private fun Route.checkSteamGame() {
        post("/steam/check") {
            val request = call.receive<SteamGame>()
            val response = when (val result = dbResult { steamMatches(request.appId, withoutSteamDecorations(request.name)) }) {
                is DataResult.Failure -> SteamGameCheckResponse(error = "Błąd bazy: ${result.error.message}")
                is DataResult.Success -> {
                    val (linked, candidates) = result.value.partition { it.linked }
                    SteamGameCheckResponse(linked.firstOrNull()?.toMatch(), candidates.map { it.toMatch() })
                }
            }
            call.respond(response)
        }
    }

    /**
     * Definiuje endpoint: POST /api/games/steam/link
     * Podpina appid do gry wybranej w popupie i otwiera ją w formularzu. Status, czas gry i oceny zostają. appid
     * podpięty do innej gry zostaje przy niej.
     */
    private fun Route.linkSteamGame() {
        post("/steam/link") {
            val request = call.receive<SteamLinkRequest>()
            val result = dbResult {
                db.transaction {
                    val owner = db.rawQuery(
                        """
                        SELECT g.id, g.name
                        FROM games.game_external_ids e
                                 JOIN games.games g ON g.id = e.game_id
                        WHERE e.site = 'STEAM'
                          AND e.external_id = @appId
                        """
                    ).fetchRow("appId" to request.appId.toString())
                    val gameName = db.rawQuery("SELECT name FROM games.games WHERE id = @id")
                        .fetchField<String>("id" to request.gameId)
                    when {
                        owner == null -> {
                            insertAppId(request.appId, request.gameId)
                            SteamLinkResponse(true, "Podpięto do „$gameName”")
                        }
                        owner.get<Int>("id") == request.gameId -> SteamLinkResponse(true, "„$gameName” już ma ten appid")
                        else -> SteamLinkResponse(false, "Ten appid jest już podpięty do „${owner.get<String>("name")}”, nic nie zmieniono")
                    }
                }
            }
            val response = when (result) {
                is DataResult.Failure -> SteamLinkResponse(false, "Błąd bazy: ${result.error.message}")
                is DataResult.Success -> result.value
            }
            if (response.success) openInForm(request.gameId)
            call.respond(response)
        }
    }

    /**
     * Definiuje endpoint: POST /api/games/steam/add
     * Dodaje grę ze strony z appid i kategoriami ze Steama, jak przy ignorowaniu, i otwiera ją w formularzu, żeby
     * ustawić status. Do tego czasu gra jest do zagrania.
     */
    private fun Route.addSteamGame() {
        post("/steam/add") {
            val game = call.receive<SteamGame>()
            val name = withoutSteamDecorations(game.name)
            val response = when (val result = dbResult { db.rawQuery(STEAM_ADD_SQL).fetchField<Int>(steamParams(game, name)) }) {
                is DataResult.Failure -> {
                    val error = result.error
                    if (error is ConstraintViolationException && error.constraint == "games_name_key") {
                        SteamLinkResponse(false, "Gra „$name” już jest w bazie, nic nie dodano")
                    } else {
                        SteamLinkResponse(false, "Błąd bazy: ${error.message}")
                    }
                }
                is DataResult.Success -> {
                    openInForm(result.value)
                    SteamLinkResponse(true, "Dodano „$name”")
                }
            }
            call.respond(response)
        }
    }

    /**
     * Definiuje endpoint: POST /api/games/open
     * Otwiera grę w formularzu aplikacji.
     */
    private fun Route.openGame() {
        post("/open") {
            openInForm(call.receive<GameOpenRequest>().gameId)
            call.respond(HttpStatusCode.NoContent)
        }
    }

    private suspend fun openInForm(gameId: Int) {
        NavigationEventBus.post(
            NavigationEvent.Navigate(
                tabId = GamesFeature.TAB_ID,
                screenId = GamesFeature.GAME_FORM_SCREEN_ID,
                payload = mapOf("entityId" to gameId)
            )
        )
    }

    private fun steamMatches(appId: Int, name: String): List<SteamCandidate> =
        db.rawQuery(STEAM_MATCHES_SQL).fetchObjects<SteamCandidate>("appId" to appId.toString(), "name" to name)

    private fun insertAppId(appId: Int, gameId: Int) {
        db.rawQuery("INSERT INTO games.game_external_ids (game_id, site, external_id) VALUES (@gameId, 'STEAM', @appId)")
            .executeUpdate("gameId" to gameId, "appId" to appId.toString())
    }
}

/** Parametry [STEAM_IGNORE_SQL] i [STEAM_ADD_SQL]; [name] to nazwa gry już bez ozdób Steama. */
private fun steamParams(game: SteamGame, name: String): Map<String, Any?> = mapOf(
    "appId" to game.appId.toString(),
    "name" to name,
    "tags" to game.tags.withPgType(PgStandardType.TEXT_ARRAY),
    "contentDescriptors" to game.contentDescriptors.withPgType(PgStandardType.INT4_ARRAY)
)

/**
 * Nazwa gry ze Steama bez ™, ® i emoji, które Steam dokleja do nazw, a w bazie prawie ich nie ma. Emoji bywają
 * sekwencjami, stąd też selektor wariantu i łącznik.
 */
private fun withoutSteamDecorations(name: String): String =
    name.replace(Regex("[\\p{So}\\uFE0F\\u200D]"), "").replace(Regex("\\s+"), " ").trim()

/** Gra z bazy pasująca do gry ze Steama; [linked], gdy pasuje po appid. */
internal data class SteamCandidate(
    val gameId: Int,
    val name: String,
    val status: GameStatus,
    val linked: Boolean
) {
    fun toMatch() = SteamGameMatch(gameId, name, status)
}

/**
 * Gry z bazy dla gry ze Steama: ta, do której appid jest podpięty, a bez niej te same dopasowania nazw co w
 * [STEAM_IGNORE_SQL], ale bez warunku kosza, bo samo podpięcie niczego nie kasuje.
 */
private const val STEAM_MATCHES_SQL = """
WITH known AS (
    SELECT g.id AS game_id, g.name, g.status, true AS linked
    FROM games.game_external_ids e
             JOIN games.games g ON g.id = e.game_id
    WHERE e.site = 'STEAM'
      AND e.external_id = @appId
),
     same_name AS (
         SELECT g.id, g.name, g.status, false
         FROM games.games g
         WHERE lower(regexp_replace(g.name, '[^[:alnum:]]+', '', 'g')) = lower(regexp_replace(@name, '[^[:alnum:]]+', '', 'g'))
           AND NOT EXISTS (SELECT 1 FROM known)
     ),
     other_editions AS (
         SELECT g.id, g.name, g.status, false
         FROM games.games g
         WHERE games.name_without_edition(g.name) = games.name_without_edition(@name)
           AND NOT EXISTS (SELECT 1 FROM known)
           AND NOT EXISTS (SELECT 1 FROM same_name)
     )
SELECT * FROM known
UNION ALL
SELECT * FROM same_name
UNION ALL
SELECT * FROM other_editions
ORDER BY name
"""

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
/**
 * Kategorie, które ma jeden z deskryptorów treści albo tagów gry ze Steama (tagi bez wielkości liter).
 */
private const val STEAM_CATEGORIES_SQL = """
         SELECT c.id, c.name
         FROM games.categories c
         WHERE c.steam_content_descriptors && @contentDescriptors
            OR EXISTS (SELECT 1
                       FROM unnest(c.steam_tags) category_tag
                                JOIN unnest(@tags) game_tag ON lower(game_tag) = lower(category_tag))
"""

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
     steam_categories AS ($STEAM_CATEGORIES_SQL),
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

/** Nowa gra do zagrania z appid i kategoriami ze Steama, jak w [STEAM_IGNORE_SQL]; zwraca jej id. */
private const val STEAM_ADD_SQL = """
WITH new_game AS (
    INSERT INTO games.games (name, status)
        VALUES (@name, 'TO_PLAY')
        RETURNING id
),
     new_app AS (
         INSERT INTO games.game_external_ids (game_id, site, external_id)
             SELECT id, 'STEAM', @appId
             FROM new_game
     ),
     added_categories AS (
         INSERT INTO games.categories_to_games (category_id, game_id)
             SELECT c.id, g.id
             FROM ($STEAM_CATEGORIES_SQL) c
                      CROSS JOIN new_game g
     )
SELECT id
FROM new_game
"""
