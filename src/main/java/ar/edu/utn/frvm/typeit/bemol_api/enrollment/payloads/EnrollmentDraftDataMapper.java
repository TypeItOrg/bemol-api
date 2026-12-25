package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.ApplicantEducationBackground;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.ApplicantHealthInclusion;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.ApplicantPreference;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.ApplicantResponsible;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentApplication;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentFormNativeBlock;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Person;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.payloads.CountrySummaryResponse;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

final class EnrollmentDraftDataMapper {
  private EnrollmentDraftDataMapper() {}

  static EnrollmentDraftData from(
      final EnrollmentApplication application,
      final boolean includeCourses,
      final boolean includeAttachments,
      final boolean includeFormDetails) {
    final var path = application.getTrainingPath();
    final var form = application.getFormState();

    return EnrollmentDraftData.builder()
        .personalData(personal(application.getApplicantPerson()))
        .academicBackground(
            form.hasBlock(EnrollmentFormNativeBlock.SCHOOLING)
                ? education(application.getEducationBackground())
                : null)
        .healthInclusion(
            form.hasBlock(EnrollmentFormNativeBlock.HEALTH_INCLUSION)
                ? health(application.getHealthInclusion())
                : null)
        .responsible(responsible(application.getResponsible()))
        .preference(resolvePreference(form, application.getPreference()))
        .careerSelection(
            path == null ? new CareerSelectionDto() : new CareerSelectionDto(path.getId()))
        .courses(
            !includeCourses || application.getCourseSelections() == null
                ? new ArrayList<>()
                : application.getCourseSelections().stream()
                    .map(
                        selection ->
                            new CourseSelectionDto(
                                selection.getCourse().getId(),
                                selection.getPreferredTeacher() == null
                                    ? null
                                    : selection.getPreferredTeacher().getId()))
                    .toList())
        .attachments(attachments(application, includeAttachments))
        .customAnswers(includeFormDetails ? form.getCustomAnswers() : null)
        .build();
  }

  private static @Nullable PreferenceDto resolvePreference(
      final ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentApplicationFormState
          form,
      final @Nullable ApplicantPreference applicantPreference) {
    final var preferences = form.hasBlock(EnrollmentFormNativeBlock.PREFERENCES);
    final var shift = preferences || form.hasBlock(EnrollmentFormNativeBlock.PREFERRED_SHIFT);
    final var media = form.hasBlock(EnrollmentFormNativeBlock.MEDIA_CONSENT_V1);
    if (!shift && !media) {
      return null;
    }
    if (applicantPreference == null) {
      return new PreferenceDto();
    }
    return PreferenceDto.builder()
        .preferredShift(shift ? applicantPreference.getPreferredShift() : null)
        .allowsImageUse(preferences && !media ? applicantPreference.isAllowsImageUse() : null)
        .isReenrolling(preferences ? applicantPreference.isReenrolling() : null)
        .previousTeacher(preferences ? applicantPreference.getPreviousTeacher() : null)
        .mediaConsent(media ? applicantPreference.getMediaConsent() : null)
        .build();
  }

  private static PersonalDataDto personal(final @Nullable Person person) {
    if (person == null) {
      return new PersonalDataDto();
    }

    return PersonalDataDto.builder()
        .firstName(person.getFirstName())
        .lastName(person.getLastName())
        .documentNumber(person.getDocumentNumber())
        .birthDate(person.getBirthDate())
        .phoneNumber(person.getPhoneNumber())
        .nationalityCountry(
            person.getNationalityCountry() == null
                ? null
                : CountrySummaryResponse.from(person.getNationalityCountry()))
        .email(person.getEmail())
        .build();
  }

  private static AcademicBackgroundDto education(
      final @Nullable ApplicantEducationBackground background) {
    if (background == null) {
      return new AcademicBackgroundDto();
    }

    return AcademicBackgroundDto.builder()
        .secondarySchool(background.getSecondarySchool())
        .currentlyStudying(background.getCurrentlyStudying())
        .educationLevel(background.getEducationLevel())
        .schoolOrigin(background.getSchoolOrigin())
        .currentGradeYear(background.getCurrentGradeYear())
        .levelCompleted(background.getLevelCompleted())
        .secondaryCompleted(background.getSecondaryCompleted())
        .secondaryDegreeTitle(background.getSecondaryDegreeTitle())
        .build();
  }

  private static HealthInclusionDto health(final @Nullable ApplicantHealthInclusion health) {
    if (health == null) {
      return new HealthInclusionDto();
    }

    return HealthInclusionDto.builder()
        .receivesReasonableAdjustments(health.isReceivesReasonableAdjustments())
        .adjustmentDetails(health.getAdjustmentDetails())
        .build();
  }

  private static ResponsibleDto responsible(final @Nullable ApplicantResponsible responsible) {
    if (responsible == null) {
      return new ResponsibleDto();
    }

    return ResponsibleDto.builder()
        .fullName(responsible.getFullName())
        .documentNumber(responsible.getDocumentNumber())
        .occupation(responsible.getOccupation())
        .phoneNumber(responsible.getPhoneNumber())
        .email(responsible.getEmail())
        .educationLevel(responsible.getEducationLevel())
        .build();
  }

  private static List<AttachmentDto> attachments(
      final EnrollmentApplication application, final boolean includeAttachments) {
    if (!includeAttachments || application.getAttachments() == null) {
      return new ArrayList<>();
    }

    return application.getAttachments().stream()
        .filter(attachment -> attachment.getDeletedAt() == null && attachment.isCurrent())
        .map(
            attachment ->
                AttachmentDto.builder()
                    .id(attachment.getId())
                    .requirementId(attachment.getRequirement().getId())
                    .originalFileName(attachment.getOriginalFileName())
                    .storagePath(null)
                    .contentType(attachment.getContentType())
                    .fileSize(attachment.getFileSize())
                    .createdAt(attachment.getCreatedAt())
                    .build())
        .toList();
  }
}
