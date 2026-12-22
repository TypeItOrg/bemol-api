package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(requiredProperties = {"id", "name", "displayOrder"})
public record SpaceAcademicResultLevelOptionResponse(UUID id, String name, int displayOrder) {}
