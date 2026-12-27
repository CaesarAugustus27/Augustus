-- Import list z MangaUpdates do asian_media.
--
-- Skąd JSON: mangaupdates_lists.js. Plik musi leżeć na dysku D: - czyta go serwer (pg_read_file), a
-- usługa PostgreSQL nie ma dostępu do katalogów w C:\Users.
--
-- Uruchomienie:
--   psql -h localhost -U postgres -d augustus -v file=D:/mu/mangaupdates-lists.json -f import_mangaupdates_lists.sql
-- Z -v dry_run=1 wszystko się wykona i wypisze, ale na końcu jest ROLLBACK.
--
-- Seria już podpięta po identyfikatorze jest pomijana, więc skrypt można puszczać wielokrotnie. Istniejącym
-- tytułom przybywa identyfikator i komiks, jeśli go nie miały; status, który już jest w bazie, zostaje, a
-- różnice względem listy wypisują się na końcu. Nic, co niejednoznaczne, nie jest wstawiane ani podpinane.
--
-- Komiksy dopasowujemy do tytułów w tym samym języku, w trzech krokach, następny tylko bez trafienia w
-- poprzednim:
--   1. dokładnie, bez wielkości liter,
--   2. po samych literach i cyfrach, bo interpunkcja i spacje w transkrypcji bywają różne,
--   3. trigramami od 0,8, ale tylko do tytułów z komiksem, które nie mają jeszcze pary na MangaUpdates.
-- Ten sam tytuł w innym języku to inna seria: japońska manga "First Love" nie jest chińską powieścią
-- "First Love". Do przejrzenia idzie dopiero wtedy, gdy tamten tytuł też ma komiks.
--
-- Powieści tylko podpinamy, i to pod tytuły, które mają już powieść. MangaUpdates nie rozróżnia LN, WN i PN,
-- a główny tytuł podaje zwykle w transkrypcji, więc powieść bez pary najczęściej jest już w bazie pod
-- tytułem z NovelUpdates.

\set ON_ERROR_STOP on

BEGIN;

CREATE FUNCTION pg_temp.title_key(title text) RETURNS text
    LANGUAGE sql IMMUTABLE AS
$$
SELECT regexp_replace(lower(title), '[^[:alnum:]]', '', 'g')
$$;

-- Listy na koncie na MangaUpdates i odpowiadające im statusy. Identyfikatory od 101 to listy własne, osobne
-- dla każdego konta. Lista spoza tego zestawu nie ma statusu i zatrzyma skrypt.
CREATE TEMP TABLE mu_statuses
(
    list   integer PRIMARY KEY,
    status asian_media.publication_status NOT NULL
) ON COMMIT DROP;
INSERT INTO mu_statuses
VALUES (0, 'READING'),        -- Reading List
       (1, 'PLAN_TO_READ'),   -- Wish List
       (2, 'COMPLETED'),      -- Complete List
       (3, 'TRASH'),          -- Unfinished List
       (4, 'READING'),        -- On Hold List
       (101, 'TRASH'),        -- Trash
       (102, 'PLAN_TO_READ'), -- Original completed
       (103, 'READING'),      -- Hiatus Reading
       (104, 'PLAN_TO_READ'), -- Original hiatus
       (105, 'PLAN_TO_READ'); -- Translated

-- Webtoon to komiks kolorowy i ciągły. Koreańskie i chińskie są takie prawie zawsze, a kategorie na
-- MangaUpdates mają niepełne, więc są webtoonami, chyba że MangaUpdates mówi wprost, że są czarno-białe.
-- Japońskie są webtoonami tylko wtedy, gdy kategorie potwierdzają jedno i drugie.
CREATE TEMP TABLE mu_list
(
    id         text PRIMARY KEY,
    title      text                           NOT NULL,
    title_key  text                           NOT NULL,
    site_type  text                           NOT NULL,
    novel      boolean                        NOT NULL,
    status     asian_media.publication_status NOT NULL,
    language   asian_media.publication_language,
    type       asian_media.publication_type
) ON COMMIT DROP;
INSERT INTO mu_list
SELECT x.id,
       c.title,
       pg_temp.title_key(c.title),
       x.type,
       x.type = 'Novel',
       s.status,
       CASE
           WHEN x.type IN ('Manga', 'Doujinshi') THEN 'JAPANESE'
           WHEN x.type = 'Manhwa' THEN 'KOREAN'
           WHEN x.type = 'Manhua' THEN 'CHINESE'
           END::asian_media.publication_language,
       CASE
           WHEN x.type IN ('Manhwa', 'Manhua')
               THEN CASE
                        WHEN x.categories ? 'Black and White Webtoon/Webcomic' AND NOT x.categories ? 'Full Color'
                            THEN upper(x.type)
                        ELSE 'WEBTOON'
               END
           WHEN x.type IN ('Manga', 'Doujinshi')
               THEN CASE
                        WHEN x.categories ? 'Full Color' AND x.categories ?| ARRAY ['Webtoon/Webcomic', 'Long Strip']
                            THEN 'WEBTOON'
                        ELSE 'MANGA'
               END
           END::asian_media.publication_type
FROM jsonb_to_recordset(pg_read_file(:'file')::jsonb) AS x (id text, title text, list integer, type text, categories jsonb)
         -- Typograficzne apostrofy i cudzysłowy zamieniamy tak samo jak aplikacja przy zapisie.
         CROSS JOIN LATERAL (SELECT regexp_replace(
                                            btrim(regexp_replace(translate(x.title, '‘’“”', '''''""'), '\s+', ' ', 'g')),
                                            CASE WHEN x.type = 'Novel' THEN '\s*\(novel\)$' ELSE '^$' END, '', 'i')) AS c (title)
         LEFT JOIN mu_statuses s USING (list);

CREATE TEMP TABLE mu_pending ON COMMIT DROP AS
SELECT l.*
FROM mu_list l
WHERE NOT EXISTS (SELECT 1
                  FROM asian_media.title_external_ids e
                  WHERE e.site = 'MANGA_UPDATES'
                    AND e.external_id = l.id);

-- comic_linked: tytuł ma już identyfikator komiksu z MangaUpdates, novel_linked: powieści.
CREATE TEMP TABLE db_titles ON COMMIT DROP AS
SELECT t.id,
       t.language,
       v.title,
       pg_temp.title_key(v.title)                                                                       AS title_key,
       EXISTS (SELECT 1
               FROM asian_media.publications p
               WHERE p.title_id = t.id
                 AND p.publication_type IN ('MANGA', 'MANHWA', 'MANHUA', 'WEBTOON'))                    AS has_comic,
       EXISTS (SELECT 1
               FROM asian_media.publications p
               WHERE p.title_id = t.id
                 AND p.publication_type IN ('LIGHT_NOVEL', 'WEB_NOVEL', 'PUBLISHED_NOVEL'))             AS has_novel,
       EXISTS (SELECT 1
               FROM asian_media.title_external_ids e
                        LEFT JOIN mu_list l ON l.id = e.external_id
               WHERE e.title_id = t.id
                 AND e.site = 'MANGA_UPDATES'
                 AND l.novel IS NOT TRUE)                                                               AS comic_linked,
       EXISTS (SELECT 1
               FROM asian_media.title_external_ids e
                        JOIN mu_list l ON l.id = e.external_id
               WHERE e.title_id = t.id
                 AND e.site = 'MANGA_UPDATES'
                 AND l.novel)                                                                           AS novel_linked
FROM asian_media.titles t
         JOIN asian_media.title_variants v ON v.title_id = t.id;

CREATE INDEX ON db_titles (id);
CREATE INDEX ON db_titles (title_key);
ANALYZE mu_pending, db_titles;

CREATE TEMP TABLE mu_matches ON COMMIT DROP AS
WITH by_key AS (
    SELECT p.id,
           d.id                                     AS title_id,
           p.novel,
           d.has_comic,
           bool_or(lower(d.title) = lower(p.title)) AS exact,
           -- Komiksy spoza Japonii, Korei i Chin nie mają u nas języka, więc wystarcza im tytuł z komiksem.
           CASE
               WHEN p.novel THEN d.has_novel
               WHEN p.language IS NULL THEN d.has_comic
               ELSE p.language = d.language
               END                                  AS same_work
    FROM mu_pending p
             JOIN db_titles d ON d.title_key = p.title_key AND p.title_key <> ''
    GROUP BY p.id, d.id, p.novel, p.language, d.language, d.has_comic, d.has_novel
),
     ranked AS (
         SELECT *,
                bool_or(same_work) OVER (PARTITION BY id)           AS any_same_work,
                bool_or(same_work AND exact) OVER (PARTITION BY id) AS any_exact
         FROM by_key
     )
SELECT id,
       title_id,
       CASE
           WHEN NOT same_work THEN 'inny język'
           WHEN exact THEN 'dokładnie'
           ELSE 'bez interpunkcji'
           END AS method
FROM ranked
WHERE (same_work AND exact = any_exact)
   OR (NOT any_same_work AND has_comic AND NOT novel);

ANALYZE mu_matches;

INSERT INTO mu_matches
WITH unpaired_titles AS MATERIALIZED (
    SELECT d.id, d.language, d.title
    FROM db_titles d
    WHERE d.has_comic
      AND NOT d.comic_linked
      AND NOT EXISTS (SELECT 1 FROM mu_matches m WHERE m.title_id = d.id AND m.method <> 'inny język')
),
     unpaired_series AS MATERIALIZED (
         SELECT p.id, p.language, p.title
         FROM mu_pending p
         WHERE NOT EXISTS (SELECT 1 FROM mu_matches m WHERE m.id = p.id)
     ),
     scored AS (
         SELECT s.id, t.id AS title_id, max(similarity(t.title, s.title)) AS score
         FROM unpaired_titles t
                  JOIN unpaired_series s USING (language)
         GROUP BY s.id, t.id
         HAVING max(similarity(t.title, s.title)) > 0.6
     )
SELECT id, title_id, CASE WHEN score >= 0.8 THEN 'podobny' ELSE 'za mało podobny' END
FROM (SELECT *,
             max(score) OVER (PARTITION BY id)       AS best_for_series,
             max(score) OVER (PARTITION BY title_id) AS best_for_title
      FROM scored) b
WHERE score = best_for_series
  AND score = best_for_title;

CREATE TEMP TABLE mu_plan ON COMMIT DROP AS
WITH matched AS (
    SELECT p.*, m.title_ids, m.methods
    FROM mu_pending p
             LEFT JOIN (SELECT id,
                               array_agg(DISTINCT title_id ORDER BY title_id) AS title_ids,
                               array_agg(DISTINCT method)                     AS methods
                        FROM mu_matches
                        GROUP BY id) m USING (id)
),
     counted AS (
         SELECT *,
                count(*) FILTER (WHERE NOT methods && ARRAY ['inny język', 'za mało podobny'])
                    OVER (PARTITION BY title_ids, novel) AS same_match_on_list
         FROM matched
     )
SELECT c.*,
       CASE
           WHEN 'inny język' = ANY (c.methods) THEN 'komiks o tym tytule, ale w innym języku'
           WHEN 'za mało podobny' = ANY (c.methods) THEN 'podobny tytuł, sprawdzić'
           WHEN cardinality(c.title_ids) > 1 THEN 'pasuje do kilku tytułów'
           WHEN c.title_ids IS NOT NULL AND c.same_match_on_list > 1 THEN 'kilka serii z list pasuje do jednego tytułu'
           WHEN EXISTS (SELECT 1
                        FROM db_titles d
                        WHERE d.id = c.title_ids[1]
                          AND CASE WHEN c.novel THEN d.novel_linked ELSE d.comic_linked END)
               THEN 'tytuł ma już inną serię z MangaUpdates'
           WHEN c.title_ids IS NULL AND c.novel THEN 'powieść bez pary w bazie'
           WHEN c.title_ids IS NULL AND c.type IS NULL THEN 'typ bez odpowiednika w bazie'
           END AS review_reason
FROM counted c;

-- Trafienie w istniejący tytuł: identyfikator, a przy tytule bez komiksu także komiks.
INSERT INTO asian_media.title_external_ids (title_id, site, external_id)
SELECT title_ids[1], 'MANGA_UPDATES', id
FROM mu_plan
WHERE review_reason IS NULL
  AND title_ids IS NOT NULL;

CREATE TEMP TABLE mu_added_comics ON COMMIT DROP AS
SELECT p.title_ids[1] AS title_id, p.type, p.status
FROM mu_plan p
WHERE p.review_reason IS NULL
  AND p.title_ids IS NOT NULL
  AND NOT p.novel
  AND NOT EXISTS (SELECT 1 FROM db_titles d WHERE d.id = p.title_ids[1] AND d.has_comic);

INSERT INTO asian_media.publications (title_id, publication_type, status, track_progress)
SELECT title_id, type, status, false
FROM mu_added_comics;

-- Brak trafienia: nowy tytuł, publikacja i identyfikator. Tytuły nie są unikalne, więc wstawionego wiersza
-- nie da się po nich połączyć z serią - identyfikatory bierzemy z sekwencji z góry, po jednym na serię.
CREATE TEMP TABLE mu_new ON COMMIT DROP AS
SELECT nextval(pg_get_serial_sequence('asian_media.titles', 'id')) AS title_id, id, title, language, type, status
FROM mu_plan
WHERE review_reason IS NULL
  AND title_ids IS NULL;

INSERT INTO asian_media.titles (id, titles, language)
    OVERRIDING SYSTEM VALUE
SELECT title_id, ARRAY [title], language
FROM mu_new;

INSERT INTO asian_media.publications (title_id, publication_type, status, track_progress)
SELECT title_id, type, status, false
FROM mu_new;

INSERT INTO asian_media.title_external_ids (title_id, site, external_id)
SELECT title_id, 'MANGA_UPDATES', id
FROM mu_new;

\echo
\echo '=== Wynik'
SELECT 'już podpięte, pominięte' AS wynik, (SELECT count(*) FROM mu_list) - (SELECT count(*) FROM mu_plan) AS serii
UNION ALL
SELECT 'podpięte: ' || CASE WHEN novel THEN 'powieści' ELSE 'komiksy' END || ', ' || methods[1], count(*)
FROM mu_plan
WHERE review_reason IS NULL
  AND title_ids IS NOT NULL
GROUP BY novel, methods[1]
UNION ALL
SELECT '  w tym z nowym komiksem przy powieści', count(*)
FROM mu_added_comics
UNION ALL
SELECT 'nowe tytuły: ' || type || ', ' || status, count(*)
FROM mu_new
GROUP BY type, status
UNION ALL
SELECT 'nic nie zrobiono: ' || review_reason, count(*)
FROM mu_plan
WHERE review_reason IS NOT NULL
GROUP BY review_reason;

\echo '=== Podpięte po podobieństwie'
SELECT p.id, p.title AS na_liscie, t.titles[1] AS w_bazie
FROM mu_plan p
         JOIN asian_media.titles t ON t.id = p.title_ids[1]
WHERE p.review_reason IS NULL
  AND p.methods[1] = 'podobny'
ORDER BY lower(p.title);

\echo '=== Do przejrzenia (powieści z kosza bez pary pominięte)'
SELECT p.review_reason                                                                                 AS powod,
       'https://www.mangaupdates.com/series/' || p.id                                                  AS seria,
       p.title                                                                                         AS na_liscie,
       p.site_type                                                                                     AS typ,
       p.status,
       (SELECT array_agg(t.id || ': ' || t.titles[1] ORDER BY t.id) FROM asian_media.titles t WHERE t.id = ANY (p.title_ids)) AS w_bazie
FROM mu_plan p
WHERE p.review_reason IS NOT NULL
  AND NOT (p.review_reason = 'powieść bez pary w bazie' AND p.status = 'TRASH')
ORDER BY p.review_reason, lower(p.title);

\echo '=== Status w bazie inny niż na liście (zostaje ten z bazy)'
SELECT t.id, t.titles[1] AS tytul, l.status AS na_liscie, array_agg(DISTINCT p.publication_type || ': ' || p.status) AS w_bazie
FROM mu_list l
         JOIN asian_media.title_external_ids e ON e.site = 'MANGA_UPDATES' AND e.external_id = l.id
         JOIN asian_media.titles t ON t.id = e.title_id
         JOIN asian_media.publications p ON p.title_id = t.id
    AND p.publication_type IN ('MANGA', 'MANHWA', 'MANHUA', 'WEBTOON')
WHERE NOT l.novel
GROUP BY l.id, t.id, l.status
HAVING NOT bool_or(p.status = l.status)
ORDER BY l.status, lower(t.titles[1]);

\if :{?dry_run}
ROLLBACK;
\else
COMMIT;
\endif
