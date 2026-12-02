package itch.eventotch.inscripciones.service;

import java.util.List;

import itch.eventotch.inscripciones.dto.InscritoDto;
import itch.eventotch.inscripciones.dto.ResolverValidacionDto;
import itch.eventotch.inscripciones.dto.SolicitudInscripcionDto;
import itch.eventotch.inscripciones.dto.ValidacionInscripcionDto;

public interface InscritoService {

	InscritoDto createInscrito(InscritoDto inscritoDto);

	InscritoDto getInscritoById(Long id);

	List<InscritoDto> getAllInscritos();

	List<InscritoDto> getInscripcionesByEvento(Long eventoId);

	List<InscritoDto> getInscripcionesByEstudiante(Long estudianteId);

	InscritoDto cancelarInscrito(Long id);

	void deleteInscrito(Long id);

	ValidacionInscripcionDto solicitarInscripcion(SolicitudInscripcionDto solicitud);

	ValidacionInscripcionDto resolverSolicitud(Long validacionId, ResolverValidacionDto resolucion, Long resolutorId);

	ValidacionInscripcionDto cancelarSolicitud(Long validacionId, Long usuarioId, boolean esAdministrador);

	List<ValidacionInscripcionDto> listarSolicitudesPendientes();

	List<ValidacionInscripcionDto> listarSolicitudesPorUsuario(Long usuarioId);
}