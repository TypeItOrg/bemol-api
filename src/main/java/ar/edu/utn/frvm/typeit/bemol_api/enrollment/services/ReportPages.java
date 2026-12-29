package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

final class ReportPages {
  private ReportPages() {}

  static PageRequest unsorted(final Pageable page) {
    return PageRequest.of(page.getPageNumber(), page.getPageSize());
  }
}
