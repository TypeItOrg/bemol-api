CREATE TABLE course_prerequisite_decisions (
    decision_id uuid PRIMARY KEY,
    institution_id uuid NOT NULL REFERENCES institutions (institution_id) ON DELETE CASCADE,
    request_id uuid NOT NULL,
    person_id uuid NOT NULL,
    student_id uuid,
    course_id uuid NOT NULL,
    study_plan_space_id uuid NOT NULL,
    application_id uuid,
    selection_id uuid,
    enrollment_id uuid,
    manual_request jsonb,
    requirements jsonb NOT NULL,
    reason text NOT NULL,
    authority_person_id uuid NOT NULL,
    authorized_at timestamptz NOT NULL,
    CONSTRAINT course_prerequisite_decisions_request_unique UNIQUE (institution_id, request_id),
    CONSTRAINT course_prerequisite_decisions_target_check CHECK (
        (application_id IS NOT NULL AND selection_id IS NOT NULL AND enrollment_id IS NULL AND manual_request IS NULL)
        OR (application_id IS NULL AND selection_id IS NULL AND enrollment_id IS NOT NULL
            AND student_id IS NOT NULL AND manual_request IS NOT NULL)
    ),
    CONSTRAINT course_prerequisite_decisions_reason_check
        CHECK (reason ~ '[^[:space:]]' AND char_length(reason) <= 1000),
    CONSTRAINT course_prerequisite_decisions_requirements_check
        CHECK (jsonb_typeof(requirements) = 'array' AND jsonb_array_length(requirements) > 0),
    CONSTRAINT course_prerequisite_decisions_enrollment_unique UNIQUE (institution_id, enrollment_id)
);

CREATE INDEX course_prerequisite_decisions_selection_idx
    ON course_prerequisite_decisions (institution_id, selection_id, authorized_at, decision_id)
    WHERE selection_id IS NOT NULL;

CREATE FUNCTION enrollment_prerequisites_satisfied(
    tenant_id uuid, applicant_id uuid, target_course_id uuid, target_application_id uuid,
    target_selection_id uuid, target_enrollment_id uuid, target_student_id uuid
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
              SELECT 1 FROM course_prerequisite_decisions decision
              WHERE decision.institution_id = tenant_id AND decision.person_id = applicant_id
                AND decision.course_id = target_course_id
                AND decision.study_plan_space_id = target.study_plan_space_id
                AND (
                    (decision.enrollment_id = target_enrollment_id AND decision.student_id = target_student_id)
                    OR (decision.selection_id = target_selection_id AND decision.application_id = target_application_id)
                )
                AND decision.requirements @> jsonb_build_array(jsonb_build_object(
                    'prerequisiteId', requirement.prerequisite_id,
                    'studyPlanSpaceId', requirement.required_study_plan_space_id,
                    'requiredCondition', requirement.required_condition
                ))
          )
    );
$$;

CREATE OR REPLACE FUNCTION enrollment_prerequisites_satisfied(
    tenant_id uuid, applicant_id uuid, target_course_id uuid
) RETURNS boolean
    LANGUAGE sql STABLE
    AS $$
    SELECT enrollment_prerequisites_satisfied(tenant_id, applicant_id, target_course_id, NULL, NULL, NULL, NULL);
$$;

CREATE OR REPLACE FUNCTION validate_application_academic_requirements() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    IF NEW.status <> 'SUBMITTED' THEN
        RETURN NEW;
    END IF;
    IF TG_OP = 'UPDATE' AND OLD.status = 'SUBMITTED' THEN
        RETURN NEW;
    END IF;
    PERFORM 1 FROM institutions WHERE institution_id = NEW.institution_id FOR UPDATE;
    IF EXISTS (
        SELECT 1 FROM enrollment_application_courses selection
        WHERE selection.institution_id = NEW.institution_id
          AND selection.enrollment_application_id = NEW.enrollment_application_id
          AND NOT enrollment_prerequisites_satisfied(
              NEW.institution_id, NEW.applicant_person_id, selection.course_id,
              NEW.enrollment_application_id, selection.enrollment_application_course_id, NULL, NULL
          )
    ) THEN
        RAISE EXCEPTION 'Academic requirements are pending' USING ERRCODE = '23514', CONSTRAINT = 'enrollment_application_academic_requirements_check';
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
    IF TG_OP = 'UPDATE' AND OLD.status = 'ENROLLED' THEN
        RETURN NEW;
    END IF;
    SELECT person_id INTO applicant_id FROM students WHERE student_id = NEW.student_id AND institution_id = NEW.institution_id;
    IF NOT enrollment_prerequisites_satisfied(
        NEW.institution_id, applicant_id, NEW.course_id,
        CASE WHEN NEW.source = 'APPLICATION' THEN NEW.enrollment_application_id END,
        CASE WHEN NEW.source = 'APPLICATION' THEN NEW.enrollment_application_course_id END,
        CASE WHEN NEW.source = 'MANUAL' THEN NEW.course_enrollment_id END, NEW.student_id
    ) THEN
        RAISE EXCEPTION 'Academic requirements are pending' USING ERRCODE = '23514', CONSTRAINT = 'course_enrollment_academic_requirements_check';
    END IF;
    RETURN NEW;
END $$;

DROP TRIGGER course_enrollment_academic_requirements ON course_enrollments;
CREATE CONSTRAINT TRIGGER course_enrollment_academic_requirements
    AFTER INSERT OR UPDATE OF academic_status, status ON course_enrollments
    DEFERRABLE INITIALLY IMMEDIATE FOR EACH ROW
    EXECUTE FUNCTION validate_course_enrollment_academic_requirements();
