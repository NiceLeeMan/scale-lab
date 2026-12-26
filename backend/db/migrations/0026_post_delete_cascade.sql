-- Run with psql -v ON_ERROR_STOP=1 after Hibernate has created the base tables.
-- If comments has yet to be introduced, its own DDL must include the same FK.
BEGIN;

SET LOCAL search_path = pg_catalog;

DO $migration$
DECLARE
    posts_table CONSTANT regclass := 'public.posts'::regclass;
    child_table regclass;
    child_post_id smallint;
    parent_post_id smallint;
    existing_fk record;
    has_cascade boolean;
BEGIN
    SELECT attnum INTO STRICT parent_post_id
    FROM pg_attribute
    WHERE attrelid = posts_table AND attname = 'post_id' AND NOT attisdropped;

    FOREACH child_table IN ARRAY ARRAY[
        'public.files'::regclass,
        'public.post_likes'::regclass,
        to_regclass('public.comments')
    ] LOOP
        IF child_table IS NULL THEN
            RAISE NOTICE 'comments table is absent; its creation DDL must add the post cascade';
            CONTINUE;
        END IF;

        SELECT attnum INTO STRICT child_post_id
        FROM pg_attribute
        WHERE attrelid = child_table AND attname = 'post_id' AND NOT attisdropped;

        has_cascade := false;
        FOR existing_fk IN
            SELECT conname, confdeltype, convalidated
            FROM pg_constraint
            WHERE contype = 'f'
              AND conrelid = child_table AND confrelid = posts_table
              AND conkey = ARRAY[child_post_id] AND confkey = ARRAY[parent_post_id]
        LOOP
            IF existing_fk.confdeltype = 'c' THEN
                IF NOT existing_fk.convalidated THEN
                    EXECUTE format('ALTER TABLE %s VALIDATE CONSTRAINT %I', child_table, existing_fk.conname);
                END IF;
                has_cascade := true;
            ELSE
                EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I', child_table, existing_fk.conname);
            END IF;
        END LOOP;

        IF NOT has_cascade THEN
            EXECUTE format(
                'ALTER TABLE %s ADD FOREIGN KEY (post_id) REFERENCES %s (post_id) ON DELETE CASCADE',
                child_table, posts_table
            );
        END IF;
    END LOOP;
END;
$migration$;

COMMIT;
