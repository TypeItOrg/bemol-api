package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.common.export.ReportExport;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.exceptions.InstitutionNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.InstitutionRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Adds the institution details that head every printed report. */
@Component
@RequiredArgsConstructor
class ReportPdfDataFactory {
  private final InstitutionRepository institutions;

  ReportExport.PdfData create(
      final UUID institutionId, final ReportExport report, final List<List<Object>> rows) {
    final var details =
        institutions
            .findWithLocationById(institutionId)
            .map(EnrollmentPdfDataMapper::institution)
            .orElseThrow(InstitutionNotFoundException::new);

    return new ReportExport.PdfData(
        new ReportExport.Institution(
            details.name(), details.address(), details.phone(), details.email()),
        report,
        rows);
  }
}
