package itch.eventotch.inscripciones.dto;

import lombok.Data;

@Data
public class ResolverValidacionDto {
	private boolean aceptar; // true = ACEPTADO, false = DENEGADO
	private String motivo; // opcional, para DENEGADO
}