-- Optional biological/legal sex for institutional enrollment and demographic reporting.
ALTER TABLE people
    ADD COLUMN sex varchar(20),
    ADD CONSTRAINT people_sex_check
        CHECK (sex IS NULL OR sex IN ('FEMALE', 'MALE', 'NON_BINARY', 'UNSPECIFIED'));
