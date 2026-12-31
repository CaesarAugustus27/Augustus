-- Stan filtra w zapisanym układzie jest typem, a nie jsonb: dokładnie to, co wybrano w popupie.

CREATE TYPE public.filter_operator AS ENUM (
    'EQUALS',
    'NOT_EQUALS',
    'LESS_THAN',
    'LESS_OR_EQUAL',
    'GREATER_THAN',
    'GREATER_OR_EQUAL',
    'RANGE',
    'OUTSIDE_RANGE',
    'CONTAINS',
    'NOT_CONTAINS',
    'STARTS_WITH',
    'ENDS_WITH',
    'ONE_OF',
    'NONE_OF',
    'HAS_ANY',
    'HAS_ALL',
    'HAS_ONLY',
    'HAS_NONE'
    );

CREATE TYPE public.list_elements AS ENUM (
    'ANY',
    'EVERY',
    'NONE'
    );

CREATE TYPE public.null_handling AS ENUM (
    'IGNORE',
    'INCLUDE',
    'EXCLUDE'
    );

CREATE TYPE public.filter_state AS
(
    operator      public.filter_operator,
    values        text[],
    elements      public.list_elements,
    match_case    boolean,
    null_handling public.null_handling
);

ALTER TYPE public.filter_config RENAME TO old_filter_config;

CREATE TYPE public.filter_config AS
(
    column_name text,
    state       public.filter_state
);

ALTER TABLE public.report_configurations
    RENAME COLUMN filters TO old_filters;

ALTER TABLE public.report_configurations
    ADD COLUMN filters public.filter_config[];

-- Przeczenie na liście to „żaden element”, a przy enumach osobny operator.
UPDATE public.report_configurations
SET filters = ARRAY(
        SELECT ROW (
                   f.column_name,
                   ROW (
                       CASE
                           WHEN c.selection AND NOT c.list THEN CASE WHEN c.negated THEN 'NONE_OF' ELSE 'ONE_OF' END
                           WHEN c.selection AND c.negated THEN 'HAS_NONE'
                           WHEN c.selection THEN CASE c.mode WHEN 'ListAll' THEN 'HAS_ALL' ELSE 'HAS_ANY' END
                           ELSE CASE c.filter_type
                                    WHEN 'NotEquals' THEN CASE WHEN c.list THEN 'EQUALS' ELSE 'NOT_EQUALS' END
                                    WHEN 'NotExact' THEN CASE WHEN c.list THEN 'EQUALS' ELSE 'NOT_EQUALS' END
                                    WHEN 'NotContains' THEN CASE WHEN c.list THEN 'CONTAINS' ELSE 'NOT_CONTAINS' END
                                    WHEN 'Contains' THEN 'CONTAINS'
                                    WHEN 'StartsWith' THEN 'STARTS_WITH'
                                    WHEN 'EndsWith' THEN 'ENDS_WITH'
                                    WHEN 'LessThan' THEN 'LESS_THAN'
                                    WHEN 'Before' THEN 'LESS_THAN'
                                    WHEN 'LessEquals' THEN 'LESS_OR_EQUAL'
                                    WHEN 'BeforeEquals' THEN 'LESS_OR_EQUAL'
                                    WHEN 'GreaterThan' THEN 'GREATER_THAN'
                                    WHEN 'After' THEN 'GREATER_THAN'
                                    WHEN 'GreaterEquals' THEN 'GREATER_OR_EQUAL'
                                    WHEN 'AfterEquals' THEN 'GREATER_OR_EQUAL'
                                    WHEN 'Range' THEN 'RANGE'
                                    ELSE 'EQUALS'
                               END
                           END::public.filter_operator,
                       CASE
                           WHEN c.selection THEN ARRAY(SELECT jsonb_array_elements_text(f.config -> 'values'))
                           WHEN c.filter_type = 'Range' THEN ARRAY [f.config ->> 'minValue', f.config ->> 'maxValue']
                           ELSE ARRAY [NULLIF(COALESCE(f.config ->> 'value', f.config ->> 'minValue'), '')]
                           END,
                       CASE
                           WHEN c.selection OR NOT c.list THEN 'ANY'
                           WHEN c.negated THEN 'NONE'
                           WHEN c.mode = 'ListAll' THEN 'EVERY'
                           ELSE 'ANY'
                           END::public.list_elements,
                       COALESCE((f.config ->> 'caseSensitive')::boolean, FALSE),
                       UPPER(f.config ->> 'nullHandling')::public.null_handling
                       )::public.filter_state
                   )::public.filter_config
        FROM UNNEST(old_filters) WITH ORDINALITY AS f(column_name, config, position)
                 CROSS JOIN LATERAL (
            SELECT f.config ->> 'mode'                       AS mode,
                   f.config ->> 'mode' <> 'Single'           AS list,
                   f.config ->> 'filterType'                 AS filter_type,
                   f.config -> 'values' IS NOT NULL          AS selection,
                   COALESCE(f.config ->> 'filterType' LIKE 'Not%', FALSE)
                       OR COALESCE(f.config ->> 'include' = 'false', FALSE) AS negated
            ) c
        ORDER BY f.position
              )
WHERE old_filters IS NOT NULL;

ALTER TABLE public.report_configurations
    DROP COLUMN old_filters;

DROP TYPE public.old_filter_config;
