-- Szerokości kolumn w zapisanym układzie. Kolumna, której użytkownik nie ruszył, nie ma wpisu.

CREATE TYPE public.width_configuration AS
(
    column_name text,
    weight      real
);

ALTER TABLE public.report_configurations
    ADD COLUMN column_widths public.width_configuration[] NOT NULL DEFAULT '{}';
