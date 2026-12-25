package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.SpaceResultCategory;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(requiredProperties = {"space", "category", "students"})
public record SpaceResultRosterResponse(
    ApprovedSpaceCountResponse space,
    SpaceResultCategory category,
    PaginatedResponse<SpaceResultStudentResponse> students) {}
