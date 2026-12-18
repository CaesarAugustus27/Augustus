-- Nazwa gry do porównania bez dopisków wydania z końca („Remastered”, „Game of the Year Edition”), z liczbami
-- rzymskimi zamienionymi na arabskie, po samych literach i cyfrach. Remake i VR to osobne gry, a rok w nawiasie
-- odróżnia gry o tej samej nazwie, więc zostają.
CREATE FUNCTION games.name_without_edition(name text) RETURNS text
    LANGUAGE sql
    IMMUTABLE STRICT PARALLEL SAFE
RETURN (
    SELECT string_agg(
                   CASE word
                       WHEN 'ii' THEN '2'
                       WHEN 'iii' THEN '3'
                       WHEN 'iv' THEN '4'
                       WHEN 'v' THEN '5'
                       WHEN 'vi' THEN '6'
                       WHEN 'vii' THEN '7'
                       WHEN 'viii' THEN '8'
                       ELSE word
                       END, '' ORDER BY position)
    FROM regexp_split_to_table(
                 regexp_replace(
                         trim(regexp_replace(regexp_replace(lower(name), '[''’™®©]', '', 'g'), '[^[:alnum:]]+', ' ', 'g')),
                         '( ((digital|game of the year|goty|definitive|enhanced|complete|ultimate|deluxe|gold|special'
                             || '|legendary|([0-9]+(st|nd|rd|th) )?anniversary|premium|standard|reloaded|extended|final'
                             || '|collectors|royal|legacy|remastered|hd) )+edition'
                             || '| (game of the year|goty|remaster|remastered|directors cut|final cut|redux|hd'
                             || '|enhanced|reloaded|definitive))+$',
                         ''),
                 ' ') WITH ORDINALITY AS words(word, position)
);
