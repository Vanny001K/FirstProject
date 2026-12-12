-- Manual PostgreSQL repair for sales.created_at values written with the old
-- JVM-UTC / Hibernate-Phnom-Penh timezone mismatch.
--
-- Stop the application before applying this script and deploy the timezone
-- fix only after this migration commits. Set the cutoff to the first
-- production timestamp at which the Sale entity began assigning Phnom Penh
-- LocalDateTime values (commit 58b54e5 is not itself a deployment timestamp).
-- The cutoff must be in Phnom Penh local time.
--
-- First run with apply_fix = false and inspect the preview. Only then change
-- it to true and run again. Keep the application stopped until the applying
-- run commits and the timezone-fixed image is ready to start. An unreplaced
-- cutoff intentionally errors before any rows can be changed.

BEGIN;

CREATE TEMP TABLE sale_created_at_fix_config (
    sale_cutover_local text NOT NULL,
    apply_fix boolean NOT NULL
) ON COMMIT DROP;

INSERT INTO sale_created_at_fix_config (sale_cutover_local, apply_fix)
VALUES ('REPLACE_WITH_VERIFIED_PRODUCTION_CUTOFF_LOCAL', false);

SELECT
    COUNT(*) AS candidate_count,
    MIN(s.created_at) AS earliest_stored_value,
    MAX(s.created_at) AS latest_stored_value
FROM sales s
CROSS JOIN sale_created_at_fix_config c
WHERE s.created_at >= c.sale_cutover_local::timestamp + INTERVAL '7 hours';

SELECT
    s.id,
    s.created_at AS stored_value,
    s.created_at - INTERVAL '7 hours' AS corrected_value
FROM sales s
CROSS JOIN sale_created_at_fix_config c
WHERE s.created_at >= c.sale_cutover_local::timestamp + INTERVAL '7 hours'
ORDER BY s.created_at, s.id
LIMIT 50;

DO $migration$
DECLARE
    sale_cutover_local timestamp without time zone;
    should_apply boolean;
    corrected_count bigint;
BEGIN
    SELECT c.sale_cutover_local::timestamp, c.apply_fix
    INTO sale_cutover_local, should_apply
    FROM pg_temp.sale_created_at_fix_config c;

    IF NOT should_apply THEN
        RAISE NOTICE 'Preview only; no sale rows were changed.';
        RETURN;
    END IF;

    CREATE TABLE IF NOT EXISTS public.sale_created_at_timezone_fix_backup (
        migration_key text NOT NULL,
        sale_id bigint NOT NULL,
        previous_created_at timestamp without time zone NOT NULL,
        PRIMARY KEY (migration_key, sale_id)
    );

    WITH affected AS (
        SELECT s.id, s.created_at
        FROM sales s
        WHERE s.created_at >= sale_cutover_local + INTERVAL '7 hours'
        FOR UPDATE
    ),
    backed_up AS (
        INSERT INTO public.sale_created_at_timezone_fix_backup (
            migration_key,
            sale_id,
            previous_created_at
        )
        SELECT 'sale-created-at-phnom-penh-v1', a.id, a.created_at
        FROM affected a
        ON CONFLICT (migration_key, sale_id) DO NOTHING
        RETURNING sale_id, previous_created_at
    )
    UPDATE sales s
    SET created_at = b.previous_created_at - INTERVAL '7 hours'
    FROM backed_up b
    WHERE s.id = b.sale_id;

    GET DIAGNOSTICS corrected_count = ROW_COUNT;
    RAISE NOTICE 'Corrected % sale rows; original timestamps are in public.sale_created_at_timezone_fix_backup.',
        corrected_count;
END
$migration$;

COMMIT;

-- Roll back the timestamp correction, if needed:
-- UPDATE sales s
-- SET created_at = b.previous_created_at
-- FROM public.sale_created_at_timezone_fix_backup b
-- WHERE b.migration_key = 'sale-created-at-phnom-penh-v1'
--   AND b.sale_id = s.id;
