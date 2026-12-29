CREATE TABLE data_import_receipts (
    validation_id uuid PRIMARY KEY,
    institution_id uuid NOT NULL REFERENCES institutions(institution_id) ON DELETE CASCADE,
    actor_id uuid NOT NULL,
    active_person_id uuid NOT NULL,
    import_type varchar(32) NOT NULL CHECK (import_type IN ('people-students', 'course-enrollments')),
    schema_version integer NOT NULL CHECK (schema_version > 0),
    file_hash varchar(64) NOT NULL CHECK (length(file_hash) = 64),
    confirmed_at timestamptz NOT NULL,
    entity_counts jsonb NOT NULL CHECK (jsonb_typeof(entity_counts) = 'object')
);

CREATE INDEX data_import_receipts_institution_idx ON data_import_receipts (institution_id);
