ALTER TABLE people
    ADD COLUMN recorded_sex varchar(10),
    ADD CONSTRAINT people_recorded_sex_check CHECK (recorded_sex IN ('MALE', 'FEMALE'));
