package minicalypso.core.scheduling;

import minicalypso.core.Services;

import java.time.LocalDate;

/** Fecha de proceso (valuation date) y servicios de la plataforma para una corrida. */
public record TaskContext(LocalDate valDate, Services services) {}
