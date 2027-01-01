-- Układ bez filtrów ma pustą tablicę, jak pozostałe tablice w tej tabeli.

UPDATE public.report_configurations
SET filters = '{}'
WHERE filters IS NULL;

ALTER TABLE public.report_configurations
    ALTER COLUMN filters SET NOT NULL;
