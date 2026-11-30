package itch.eventotch.inscripciones.dto;

import lombok.Data;

@Data
public class UsuarioExternoDto {
	private Long id;
	private String nombre;
	private String apellidos;
	private String numeroControl;
	private String email;
	private String tipoUsuario; // ESTUDIANTE, DOCENTE, ADMINISTRADOR, ORGANIZADOR, INVITADO
	private String estado; // ACTIVO, INACTIVO
}