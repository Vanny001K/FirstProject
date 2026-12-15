DO $$
BEGIN
    IF to_regclass('sales') IS NOT NULL THEN
        IF EXISTS (
           SELECT 1
           FROM information_schema.columns
           WHERE table_schema = current_schema()
             AND table_name = 'sales'
             AND column_name = 'converted_from_draft'
        ) THEN
            UPDATE sales
            SET converted_from_draft = FALSE
            WHERE converted_from_draft IS NULL;

            ALTER TABLE sales
                ALTER COLUMN converted_from_draft SET DEFAULT FALSE;

            ALTER TABLE sales
                ALTER COLUMN converted_from_draft SET NOT NULL;
        ELSE
            ALTER TABLE sales
                ADD COLUMN converted_from_draft BOOLEAN NOT NULL DEFAULT FALSE;
        END IF;
    END IF;
END
$$;
