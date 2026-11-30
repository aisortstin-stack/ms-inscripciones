package itch.eventotch.inscripciones.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import lombok.Data;

@Data
public class ReservaExternaDto {
	private Long id;
	private Long eventoId;
	private Long espacioId;
	private LocalDate fecha;
	private LocalTime horaInicio;
	private LocalTime horaFin;
	private String estado; // RESERVADA, LIBERADA
}