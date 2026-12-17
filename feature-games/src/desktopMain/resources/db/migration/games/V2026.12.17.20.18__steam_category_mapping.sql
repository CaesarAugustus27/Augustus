-- Co ze Steama daje grze kategorię, gdy gra przychodzi z zignorowania (GamesApi). Deskryptory treści to numery
-- Steama, tagi to nazwy ze sklepu po polsku. Pustą listę ma kategoria, której Steam nie nadaje; tego, czego nie ma
-- w żadnej kategorii, się nie zapisuje.
ALTER TABLE games.categories
    ADD COLUMN steam_content_descriptors integer[] NOT NULL DEFAULT '{}',
    ADD COLUMN steam_tags                text[]    NOT NULL DEFAULT '{}';
