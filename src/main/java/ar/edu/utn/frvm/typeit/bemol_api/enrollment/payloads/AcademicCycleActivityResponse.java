package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(
    requiredProperties = {
      "year",
      "students",
      "courses",
      "active",
      "completed",
      "withdrawn",
      "approvals"
    })
public record AcademicCycleActivityResponse(
    int year,
    long students,
    long courses,
    long active,
    long completed,
    long withdrawn,
    long approvals) {

  public static AcademicCycleActivityResponse empty(final int year) {
    return new AcademicCycleActivityResponse(year, 0, 0, 0, 0, 0, 0);
  }
}
