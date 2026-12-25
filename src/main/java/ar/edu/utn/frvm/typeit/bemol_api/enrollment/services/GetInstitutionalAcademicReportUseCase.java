package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicReportSection.*;
import static ar.edu.utn.frvm.typeit.bemol_api.security.handlers.SecurityErrorMessages.DEFAULT_FORBIDDEN_MESSAGE;

import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicYearNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicYearRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.PermissionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicReportSection;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.InstitutionalAcademicReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.SpaceResultRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicCycleActivityResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstitutionalAcademicReportResponse;
import java.util.EnumMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetInstitutionalAcademicReportUseCase {
  private static final Set<UUID> UNRESTRICTED_PATHS = Set.of(new UUID(0, 0));

  private final AcademicYearRepository academicYears;
  private final InstitutionalAcademicReportRepository reports;
  private final SpaceResultRepository spaceResults;
  private final ScopedAuthorizationService authorization;
  private final InstrumentReportUseCase instrumentReports;

  @Transactional(readOnly = true)
  public InstitutionalAcademicReportResponse execute(
      final UUID institutionId,
      final UUID academicYearId,
      final @Nullable AcademicReportSection section) {
    final var grants = allowedSections(section);
    final var sections = List.copyOf(grants.keySet());
    final int year = academicYear(institutionId, academicYearId);
    grants.values().removeIf(access -> !yearVisible(institutionId, academicYearId, access));
    if (grants.isEmpty()) {
      throw new AcademicYearNotFoundException();
    }

    final var overview = grants.get(OVERVIEW);
    final var teachers = grants.get(TEACHERS);
    final var approvals = grants.get(APPROVALS);
    final var instruments = grants.get(INSTRUMENTS);
    final var history =
        overview == null
            ? null
            : reports.summarizeCycles(
                institutionId, year - 5, year, overview.institutional(), paths(overview));
    final var cycle =
        history == null
            ? null
            : history.stream()
                .filter(activity -> activity.year() == year)
                .findFirst()
                .orElseGet(() -> AcademicCycleActivityResponse.empty(year));

    return new InstitutionalAcademicReportResponse(
        sections,
        cycle,
        history,
        teachers == null
            ? null
            : reports
                .countStudentsByTeacher(
                    institutionId,
                    academicYearId,
                    teachers.institutional(),
                    paths(teachers),
                    null,
                    null,
                    Pageable.unpaged())
                .getContent(),
        approvals == null
            ? null
            : spaceResults
                .countApprovalsBySpace(
                    institutionId,
                    academicYearId,
                    approvals.institutional(),
                    paths(approvals),
                    null,
                    null,
                    null,
                    null,
                    Pageable.unpaged())
                .getContent(),
        instruments == null
            ? null
            : instrumentReports.summarize(institutionId, academicYearId, instruments));
  }

  private EnumMap<AcademicReportSection, PermissionAccess> allowedSections(
      final @Nullable AcademicReportSection requested) {
    final var grants =
        new EnumMap<AcademicReportSection, PermissionAccess>(AcademicReportSection.class);
    for (final var section : AcademicReportSection.values()) {
      if (requested != null && requested != section) {
        continue;
      }
      final var access = authorization.managementAccess(section.getPermission());
      if (access.institutional() || !access.trainingPathIds().isEmpty()) {
        grants.put(section, access);
      }
    }
    if (grants.isEmpty()) {
      throw new AccessDeniedException(DEFAULT_FORBIDDEN_MESSAGE);
    }
    return grants;
  }

  private int academicYear(final UUID institutionId, final UUID academicYearId) {
    return academicYears
        .findByIdAndInstitution_Id(academicYearId, institutionId)
        .orElseThrow(AcademicYearNotFoundException::new)
        .getYear();
  }

  private boolean yearVisible(
      final UUID institutionId, final UUID academicYearId, final PermissionAccess access) {
    return access.institutional()
        || reports.hasCoursesInPaths(institutionId, academicYearId, access.trainingPathIds());
  }

  private Set<UUID> paths(final PermissionAccess access) {
    return access.institutional() ? UNRESTRICTED_PATHS : access.trainingPathIds();
  }
}
