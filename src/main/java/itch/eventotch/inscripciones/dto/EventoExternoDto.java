package itch.eventotch.inscripciones.dto;

import lombok.Data;

@Data
public class EventoExternoDto {
	private Long id;
	private String titulo;
	private Integer cupoMaximo;
	private String estado;
	private Boolean esAlAireLibre;
}