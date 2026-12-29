package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollmentGrade;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.CourseEnrollmentGradeRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.CreateCourseEnrollmentGradeRequest;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CourseEnrollmentGradeImport {
  private final CourseEnrollmentGradeRepository grades;
  private final CourseEnrollmentGradeJournal journal;
  private final Clock clock;

  @Transactional(propagation = Propagation.MANDATORY)
  public void register(
      CourseEnrollment enrollment,
      List<CreateCourseEnrollmentGradeRequest> requests,
      boolean publish,
      UUID actor) {
    for (var request : requests) {
      var grade =
          CourseEnrollmentGrade.create(
              enrollment.getInstitution(),
              enrollment,
              request.evaluation(),
              request.value(),
              actor);
      grades.save(grade);
      journal.recordCreated(enrollment.getInstitution(), enrollment, grade, actor);
      if (publish) {
        var before = CourseEnrollmentGradeAudit.GradeSnapshot.of(grade);
        grade.publish(actor, clock.instant());
        journal.recordPublished(grade, before, actor);
      }
    }
  }
}
