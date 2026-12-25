package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.REPORT_INSTRUMENTS_READ;
import static ar.edu.utn.frvm.typeit.bemol_api.security.handlers.SecurityErrorMessages.DEFAULT_FORBIDDEN_MESSAGE;

import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicYearNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.InstrumentNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.TrainingPathNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicYearRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.TrainingPathRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.AccessScope;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.PermissionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.common.search.SearchNormalization;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.InstitutionalAcademicReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.InstrumentReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentEnrollmentCountResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentReportClassResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentReportDetailResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentReportOptionResponse;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InstrumentReportUseCase {
  private static final Set<UUID> UNRESTRICTED_PATHS = Set.of(new UUID(0, 0));

  private final ScopedAuthorizationService authorization;
  private final AcademicYearRepository academicYears;
  private final TrainingPathRepository trainingPaths;
  private final InstrumentReportRepository instruments;
  private final InstitutionalAcademicReportRepository reports;
  private final AcademicReportClassDetailService detailService;

  @Transactional(readOnly = true)
  public PaginatedResponse<InstrumentEnrollmentCountResponse> list(
      final UUID institutionId,
      final UUID academicYearId,
      final @Nullable UUID trainingPathId,
      final @Nullable UUID instrumentId,
      final @Nullable String search,
      final Pageable pageable) {
    final var access = accessForCycle(institutionId, academicYearId, trainingPathId);
    if (instrumentId != null
        && queryOptions(
                institutionId, academicYearId, instrumentId, null, access, PageRequest.of(0, 1))
            .isEmpty()) {
      throw new InstrumentNotFoundException();
    }

    return PaginatedResponse.from(
        instruments.summarize(
            institutionId,
            academicYearId,
            instrumentId,
            normalize(search),
            access.institutional(),
            paths(access),
            pageWithoutSort(pageable)));
  }

  @Transactional(readOnly = true)
  public PaginatedResponse<InstrumentReportOptionResponse> options(
      final UUID institutionId,
      final UUID academicYearId,
      final @Nullable UUID trainingPathId,
      final @Nullable UUID instrumentId,
      final @Nullable String search,
      final Pageable pageable) {
    final var access = accessForCycle(institutionId, academicYearId, trainingPathId);
    return PaginatedResponse.from(
        queryOptions(
            institutionId,
            academicYearId,
            instrumentId,
            normalize(search),
            access,
            pageWithoutSort(pageable)));
  }

  @Transactional(readOnly = true)
  public List<InstrumentEnrollmentCountResponse> countInstruments(
      final UUID institutionId, final UUID academicYearId) {
    final var access = accessForCycle(institutionId, academicYearId, null);
    return summarize(institutionId, academicYearId, access);
  }

  List<InstrumentEnrollmentCountResponse> summarize(
      final UUID institutionId, final UUID academicYearId, final PermissionAccess access) {
    return instruments
        .summarize(
            institutionId,
            academicYearId,
            null,
            null,
            access.institutional(),
            paths(access),
            Pageable.unpaged())
        .getContent();
  }

  @Transactional(readOnly = true)
  public InstrumentReportDetailResponse detail(
      final UUID institutionId,
      final UUID academicYearId,
      final @Nullable UUID trainingPathId,
      final UUID instrumentId,
      final @Nullable UUID classId,
      final @Nullable CourseEnrollmentStatus status,
      final @Nullable AcademicEnrollmentStatus academicStatus,
      final Pageable pageable) {
    final var scope = detailScope(institutionId, academicYearId, trainingPathId, instrumentId);
    final var instrument = selectedInstrument(scope, trainingPathId);

    final var roster =
        detailService.roster(scope, classId, status, academicStatus, pageWithoutSort(pageable));
    return new InstrumentReportDetailResponse(
        instrument, roster.enrollments(), roster.selectedClassLabel());
  }

  @Transactional(readOnly = true)
  public PaginatedResponse<InstrumentReportClassResponse> classes(
      final UUID institutionId,
      final UUID academicYearId,
      final @Nullable UUID trainingPathId,
      final UUID instrumentId,
      final Pageable pageable) {
    final var scope = detailScope(institutionId, academicYearId, trainingPathId, instrumentId);
    selectedInstrument(scope, trainingPathId);
    return detailService.classes(scope, pageWithoutSort(pageable));
  }

  InstrumentEnrollmentCountResponse instrument(
      final UUID institutionId,
      final UUID academicYearId,
      final @Nullable UUID trainingPathId,
      final UUID instrumentId) {
    return selectedInstrument(
        detailScope(institutionId, academicYearId, trainingPathId, instrumentId), trainingPathId);
  }

  private InstrumentEnrollmentCountResponse selectedInstrument(
      final AcademicReportClassDetailService.Scope scope, final @Nullable UUID trainingPathId) {
    final var match =
        instruments.summarize(
            scope.institutionId(),
            scope.academicYearId(),
            scope.instrumentId(),
            null,
            scope.allPaths(),
            scope.paths(),
            PageRequest.of(0, 1));
    if (!match.isEmpty() || trainingPathId == null) {
      return match.stream().findFirst().orElseThrow(InstrumentNotFoundException::new);
    }

    final var catalog = accessForCycle(scope.institutionId(), scope.academicYearId(), null);
    return instruments
        .summarize(
            scope.institutionId(),
            scope.academicYearId(),
            scope.instrumentId(),
            null,
            catalog.institutional(),
            paths(catalog),
            PageRequest.of(0, 1))
        .stream()
        .map(InstrumentEnrollmentCountResponse::withoutOffer)
        .findFirst()
        .orElseThrow(InstrumentNotFoundException::new);
  }

  private AcademicReportClassDetailService.Scope detailScope(
      final UUID institutionId,
      final UUID academicYearId,
      final @Nullable UUID trainingPathId,
      final UUID instrumentId) {
    final var access = accessForCycle(institutionId, academicYearId, trainingPathId);
    return new AcademicReportClassDetailService.Scope(
        institutionId, academicYearId, instrumentId, null, access.institutional(), paths(access));
  }

  private PermissionAccess accessForCycle(
      final UUID institutionId, final UUID academicYearId, final @Nullable UUID trainingPathId) {
    final var access = authorization.managementAccess(REPORT_INSTRUMENTS_READ);
    if (!access.institutional() && access.trainingPathIds().isEmpty()) {
      throw new AccessDeniedException(DEFAULT_FORBIDDEN_MESSAGE);
    }
    if (academicYears.findByIdAndInstitution_Id(academicYearId, institutionId).isEmpty()
        || (!access.institutional()
            && !reports.hasCoursesInPaths(
                institutionId, academicYearId, access.trainingPathIds()))) {
      throw new AcademicYearNotFoundException();
    }
    if (trainingPathId == null) {
      return access;
    }
    if (!access.includes(trainingPathId)
        || trainingPaths.findByIdAndInstitution_Id(trainingPathId, institutionId).isEmpty()) {
      throw new TrainingPathNotFoundException();
    }
    return new PermissionAccess(AccessScope.TRAINING_PATHS, Set.of(trainingPathId));
  }

  private Page<InstrumentReportOptionResponse> queryOptions(
      final UUID institutionId,
      final UUID academicYearId,
      final @Nullable UUID instrumentId,
      final @Nullable String normalizedSearch,
      final PermissionAccess access,
      final Pageable pageable) {
    return instruments.options(
        institutionId,
        academicYearId,
        instrumentId,
        normalizedSearch,
        access.institutional(),
        paths(access),
        pageable);
  }

  private Set<UUID> paths(final PermissionAccess access) {
    return access.institutional() ? UNRESTRICTED_PATHS : access.trainingPathIds();
  }

  private Pageable pageWithoutSort(final Pageable pageable) {
    return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
  }

  private @Nullable String normalize(final @Nullable String search) {
    final var value = SearchNormalization.normalizeSearch(search);
    return value == null ? null : SearchNormalization.normalizeForComparison(value);
  }
}
