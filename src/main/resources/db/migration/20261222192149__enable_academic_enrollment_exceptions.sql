ALTER TABLE academic_enrollment_exceptions
    ADD COLUMN course_enrollment_id uuid NOT NULL;

ALTER TABLE academic_enrollment_exceptions
    ADD CONSTRAINT academic_enrollment_exceptions_enrollment_fk
        FOREIGN KEY (institution_id, course_enrollment_id)
        REFERENCES course_enrollments (institution_id, course_enrollment_id);

ALTER TABLE academic_enrollment_exceptions
    ADD CONSTRAINT academic_enrollment_exceptions_enrollment_prerequisite_unique
        UNIQUE (course_enrollment_id, prerequisite_id);

CREATE INDEX academic_exceptions_enrollment_idx
    ON academic_enrollment_exceptions (institution_id, course_enrollment_id);

CREATE FUNCTION course_enrollment_prerequisites_satisfied(
    tenant_id uuid,
    applicant_id uuid,
    target_course_id uuid,
    enrollment_id uuid
) RETURNS boolean
    LANGUAGE sql STABLE
    AS $$
    SELECT NOT EXISTS (
        SELECT 1 FROM prerequisites requirement
        JOIN courses target ON target.study_plan_space_id = requirement.target_study_plan_space_id
        WHERE target.course_id = target_course_id AND target.institution_id = tenant_id
          AND requirement.requirement_stage = 'TO_ENROLL'
          AND NOT EXISTS (
              SELECT 1 FROM course_enrollments evidence
              JOIN students student ON student.student_id = evidence.student_id AND student.institution_id = tenant_id
              JOIN courses prior_course ON prior_course.course_id = evidence.course_id AND prior_course.institution_id = tenant_id
              WHERE evidence.institution_id = tenant_id AND student.person_id = applicant_id
                AND prior_course.study_plan_space_id = requirement.required_study_plan_space_id
                AND evidence.status IN ('ENROLLED', 'COMPLETED')
                AND (evidence.academic_status IN ('PROMOTED', 'PASSED')
                    OR requirement.required_condition = 'REGULAR' AND evidence.academic_status = 'REGULARIZED')
          )
          AND NOT EXISTS (
              SELECT 1 FROM academic_enrollment_exceptions ex
              WHERE ex.institution_id = tenant_id
                AND ex.course_enrollment_id = enrollment_id
                AND ex.person_id = applicant_id
                AND ex.course_id = target_course_id
                AND ex.prerequisite_id = requirement.prerequisite_id
          )
    );
$$;

CREATE OR REPLACE FUNCTION validate_academic_enrollment_exception() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
DECLARE
    enrollment_person_id uuid;
    enrollment_course_id uuid;
    course_space_id uuid;
    req prerequisites%ROWTYPE;
BEGIN
    IF TG_OP IN ('UPDATE', 'DELETE') THEN
        RAISE EXCEPTION 'Academic enrollment exceptions are immutable'
            USING ERRCODE = '23514', CONSTRAINT = 'academic_exception_immutable';
    END IF;

    SELECT s.person_id, ce.course_id
    INTO enrollment_person_id, enrollment_course_id
    FROM course_enrollments ce
    JOIN students s ON s.student_id = ce.student_id AND s.institution_id = ce.institution_id
    WHERE ce.course_enrollment_id = NEW.course_enrollment_id
      AND ce.institution_id = NEW.institution_id;

    IF enrollment_person_id IS NULL
       OR enrollment_person_id IS DISTINCT FROM NEW.person_id
       OR enrollment_course_id IS DISTINCT FROM NEW.course_id THEN
        RAISE EXCEPTION 'Academic enrollment exception does not match enrollment'
            USING ERRCODE = '23514', CONSTRAINT = 'academic_exception_enrollment_consistency';
    END IF;

    SELECT study_plan_space_id
    INTO course_space_id
    FROM courses
    WHERE course_id = NEW.course_id
      AND institution_id = NEW.institution_id;

    SELECT * INTO req
    FROM prerequisites
    WHERE prerequisite_id = NEW.prerequisite_id;

    IF req.prerequisite_id IS NULL
       OR req.requirement_stage <> 'TO_ENROLL'
       OR req.target_study_plan_space_id IS DISTINCT FROM course_space_id
       OR req.required_study_plan_space_id IS DISTINCT FROM NEW.required_study_plan_space_id
       OR req.required_condition IS DISTINCT FROM NEW.required_condition THEN
        RAISE EXCEPTION 'Academic enrollment exception does not match prerequisite'
            USING ERRCODE = '23514', CONSTRAINT = 'academic_exception_prerequisite_consistency';
    END IF;

    RETURN NEW;
END $$;

CREATE OR REPLACE FUNCTION validate_course_enrollment_academic_requirements() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
DECLARE applicant_id uuid;
BEGIN
    PERFORM 1 FROM institutions WHERE institution_id = NEW.institution_id FOR UPDATE;
    IF NEW.status <> 'ENROLLED' THEN
        RETURN NEW;
    END IF;
    -- Updating an existing result must not invalidate historical enrollments.
    IF TG_OP = 'UPDATE' AND OLD.status = 'ENROLLED' THEN
        RETURN NEW;
    END IF;
    SELECT person_id INTO applicant_id FROM students WHERE student_id = NEW.student_id AND institution_id = NEW.institution_id;
    IF NOT course_enrollment_prerequisites_satisfied(NEW.institution_id, applicant_id, NEW.course_id, NEW.course_enrollment_id) THEN
        RAISE EXCEPTION 'Academic requirements are pending' USING ERRCODE = '23514', CONSTRAINT = 'course_enrollment_academic_requirements_check';
    END IF;
    RETURN NEW;
END $$;

DROP TRIGGER course_enrollment_academic_requirements ON course_enrollments;

CREATE CONSTRAINT TRIGGER course_enrollment_academic_requirements
    AFTER INSERT OR UPDATE OF academic_status, status ON course_enrollments
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION validate_course_enrollment_academic_requirements();

INSERT INTO permissions (created_at, updated_at, permission_id, scope, code, description)
VALUES (
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    md5('institution:course-enrollment:prerequisite-exception')::uuid,
    'INSTITUTION',
    'institution:course-enrollment:prerequisite-exception',
    'Autorizar excepciones de correlatividades'
)
ON CONFLICT (code) DO UPDATE
SET description = EXCLUDED.description,
    scope = EXCLUDED.scope,
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.role_id, p.permission_id
FROM roles r
JOIN permissions p ON p.code = 'institution:course-enrollment:prerequisite-exception'
WHERE r.scope = 'INSTITUTION'
  AND r.code = 'INSTITUTIONAL_AUTHORITY'
ON CONFLICT DO NOTHING;
