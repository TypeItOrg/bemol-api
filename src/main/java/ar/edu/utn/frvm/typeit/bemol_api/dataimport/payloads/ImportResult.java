package ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record ImportResult(
    UUID runId,
    String type,
    Instant confirmedAt,
    UUID actorId,
    String status,
    Map<String, Integer> entityCounts) {}
