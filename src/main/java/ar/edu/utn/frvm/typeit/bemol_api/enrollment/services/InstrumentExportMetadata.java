package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicYearNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.TrainingPathNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicYearRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.TrainingPathRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentEnrollmentCountResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentExportQuery;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class InstrumentExportMetadata {
  private final AcademicYearRepository years;
  private final TrainingPathRepository paths;

  Map<String, Object> period(
      final UUID institutionId, final UUID yearId, final @Nullable UUID pathId) {
    final var year =
        years
            .findByIdAndInstitution_Id(yearId, institutionId)
            .orElseThrow(AcademicYearNotFoundException::new);
    final var filters = new LinkedHashMap<String, Object>();
    filters.put("Ciclo lectivo", year.getYear());
    if (year.getStartDate() != null) {
      filters.put("Inicio del ciclo", year.getStartDate());
    }
    if (year.getEndDate() != null) {
      filters.put("Fin del ciclo", year.getEndDate());
    }
    filters.put(
        "Trayecto",
        pathId == null
            ? "Todos los autorizados"
            : paths
                .findByIdAndInstitution_Id(pathId, institutionId)
                .orElseThrow(TrainingPathNotFoundException::new)
                .getName());

    return filters;
  }

  Map<String, Object> detailFilters(
      final UUID institutionId,
      final InstrumentExportQuery query,
      final InstrumentEnrollmentCountResponse instrument) {
    final var filters = period(institutionId, query.academicYearId(), query.trainingPathId());
    filters.put("Instrumento", instrument.instrumentName());
    return filters;
  }
}
