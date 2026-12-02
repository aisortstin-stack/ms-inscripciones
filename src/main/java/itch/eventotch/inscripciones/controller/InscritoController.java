package itch.eventotch.inscripciones.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import itch.eventotch.inscripciones.config.UsuarioAutenticado;
import itch.eventotch.inscripciones.dto.InscritoDto;
import itch.eventotch.inscripciones.dto.ResolverValidacionDto;
import itch.eventotch.inscripciones.dto.SolicitudInscripcionDto;
import itch.eventotch.inscripciones.dto.ValidacionInscripcionDto;
import itch.eventotch.inscripciones.service.InscritoService;
import lombok.AllArgsConstructor;

@RestController
@AllArgsConstructor
@RequestMapping("/api/v1/inscripciones")
public class InscritoController {

	private InscritoService inscritoService;

	@PostMapping
	public ResponseEntity<InscritoDto> createInscrito(@RequestBody InscritoDto inscritoDto,
			@AuthenticationPrincipal UsuarioAutenticado yo) {
		if (!yo.esDuenoOAdmin(inscritoDto.getEstudianteId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo puedes inscribirte a ti mismo");
		}
		InscritoDto saved = inscritoService.createInscrito(inscritoDto);
		return new ResponseEntity<>(saved, HttpStatus.CREATED);
	}

	@GetMapping("/{id}")
	public ResponseEntity<InscritoDto> getInscritoById(@PathVariable Long id,
			@AuthenticationPrincipal UsuarioAutenticado yo) {
		InscritoDto dto = inscritoService.getInscritoById(id);
		if (!yo.esDuenoOAdmin(dto.getEstudianteId()) && !"ORGANIZADOR".equals(yo.rol())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No es tu inscripción");
		}
		return ResponseEntity.ok(dto);
	}

	@GetMapping
	public ResponseEntity<List<InscritoDto>> getAllInscritos() {
		return ResponseEntity.ok(inscritoService.getAllInscritos());
	}

	@GetMapping("/evento/{eventoId}")
	public ResponseEntity<List<InscritoDto>> getByEvento(@PathVariable Long eventoId) {
		return ResponseEntity.ok(inscritoService.getInscripcionesByEvento(eventoId));
	}

	@GetMapping("/estudiante/{estudianteId}")
	public ResponseEntity<List<InscritoDto>> getByEstudiante(@PathVariable Long estudianteId,
			@AuthenticationPrincipal UsuarioAutenticado yo) {
		if (!yo.esDuenoOAdmin(estudianteId) && !"ORGANIZADOR".equals(yo.rol())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo puedes ver tus propias inscripciones");
		}
		return ResponseEntity.ok(inscritoService.getInscripcionesByEstudiante(estudianteId));
	}

	@PatchMapping("/{id}/cancelar")
	public ResponseEntity<InscritoDto> cancelar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado yo) {
		InscritoDto dto = inscritoService.getInscritoById(id);
		if (!yo.esDuenoOAdmin(dto.getEstudianteId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo puedes cancelar tus propias inscripciones");
		}
		return ResponseEntity.ok(inscritoService.cancelarInscrito(id));
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<String> deleteInscrito(@PathVariable Long id) {
		inscritoService.deleteInscrito(id);
		return ResponseEntity.ok("Inscripción eliminada correctamente con el ID: " + id);
	}

	// El invitado/docente pide inscribirse
	@PostMapping("/solicitudes")
	public ResponseEntity<ValidacionInscripcionDto> solicitar(@RequestBody SolicitudInscripcionDto solicitud,
			@AuthenticationPrincipal UsuarioAutenticado yo) {
		// Solo puede solicitar para sí mismo
		if (!yo.esDuenoOAdmin(solicitud.getUsuarioId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo puedes solicitar tu propia inscripción");
		}
		return new ResponseEntity<>(inscritoService.solicitarInscripcion(solicitud), HttpStatus.CREATED);
	}

	// ORGANIZADOR/ADMINISTRADOR lista las pendientes
	@GetMapping("/solicitudes/pendientes")
	public ResponseEntity<List<ValidacionInscripcionDto>> pendientes() {
		return ResponseEntity.ok(inscritoService.listarSolicitudesPendientes());
	}

	// El usuario ve sus propias solicitudes
	@GetMapping("/solicitudes/usuario/{usuarioId}")
	public ResponseEntity<List<ValidacionInscripcionDto>> porUsuario(@PathVariable Long usuarioId,
			@AuthenticationPrincipal UsuarioAutenticado yo) {
		if (!yo.esDuenoOAdmin(usuarioId) && !"ORGANIZADOR".equals(yo.rol())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo puedes ver tus propias solicitudes");
		}
		return ResponseEntity.ok(inscritoService.listarSolicitudesPorUsuario(usuarioId));
	}

	// El invitado/docente retira su propia solicitud pendiente
	@PatchMapping("/solicitudes/{id}/cancelar")
	public ResponseEntity<ValidacionInscripcionDto> cancelarSolicitud(@PathVariable Long id,
			@AuthenticationPrincipal UsuarioAutenticado yo) {
		return ResponseEntity.ok(inscritoService.cancelarSolicitud(id, yo.usuarioId(), yo.esAdministrador()));
	}

	// ORGANIZADOR/ADMINISTRADOR acepta o deniega
	@PatchMapping("/solicitudes/{id}/resolver")
	public ResponseEntity<ValidacionInscripcionDto> resolver(@PathVariable Long id,
			@RequestBody ResolverValidacionDto resolucion, @AuthenticationPrincipal UsuarioAutenticado yo) {
		return ResponseEntity.ok(inscritoService.resolverSolicitud(id, resolucion, yo.usuarioId()));
	}
}