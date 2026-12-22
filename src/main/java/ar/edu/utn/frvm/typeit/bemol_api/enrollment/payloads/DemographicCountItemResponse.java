package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(requiredProperties = {"key", "label", "count"})
public record DemographicCountItemResponse(String key, String label, int count) {}
