package itch.eventotch.inscripciones.dto;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class ValidacionInscripcionDto {
	private Long id;
	private Long usuarioId;
	private Long eventoId;
	private String estado;
	private LocalDateTime fechaSolicitud;
	private LocalDateTime fechaResolucion;
	private Long resueltoPor;
	private String motivo;
}