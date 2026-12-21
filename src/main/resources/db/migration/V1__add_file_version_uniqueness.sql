-- =====================================================
-- CLOUDVAULT V1
-- Database-Level File Version Uniqueness
-- =====================================================

-- 1. Add normalized filename column.
ALTER TABLE files
    ADD COLUMN normalized_filename VARCHAR(255);

-- 2. Populate normalized filenames for existing records.
UPDATE files
SET normalized_filename = LOWER(original_filename);

-- 3. Backfill missing version numbers, if any.
WITH existing_max AS (
    SELECT
        owner_id,
        LOWER(original_filename) AS filename,
        COALESCE(MAX(version_number), 0) AS max_version
    FROM files
    WHERE version_number IS NOT NULL
    GROUP BY owner_id, LOWER(original_filename)
),
     missing_versions AS (
         SELECT
             id,
             owner_id,
             LOWER(original_filename) AS filename,
             ROW_NUMBER() OVER (
            PARTITION BY owner_id, LOWER(original_filename)
            ORDER BY uploaded_at, id
        ) AS row_number
         FROM files
         WHERE version_number IS NULL
     ),
     numbered_versions AS (
         SELECT
             m.id,
             COALESCE(e.max_version, 0) + m.row_number AS new_version
         FROM missing_versions m
                  LEFT JOIN existing_max e
                            ON e.owner_id = m.owner_id
                                AND e.filename = m.filename
     )
UPDATE files f
SET version_number = n.new_version
    FROM numbered_versions n
WHERE f.id = n.id;

-- 4. Enforce NOT NULL constraints.
ALTER TABLE files
    ALTER COLUMN normalized_filename SET NOT NULL;

ALTER TABLE files
    ALTER COLUMN version_number SET NOT NULL;

ALTER TABLE files
    ALTER COLUMN owner_id SET NOT NULL;

-- 5. Enforce database-level version uniqueness.
ALTER TABLE files
    ADD CONSTRAINT uk_files_owner_filename_version
        UNIQUE (
                owner_id,
                normalized_filename,
                version_number
            );