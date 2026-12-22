package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import java.util.UUID;

public record InstrumentOptionRow(UUID instrumentId, String instrumentName, boolean active) {}
