package itch.eventotch.inscripciones.service.impl;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import itch.eventotch.inscripciones.client.AgendaClient;
import itch.eventotch.inscripciones.client.EventosClient;
import itch.eventotch.inscripciones.client.NotificacionClient;
import itch.eventotch.inscripciones.client.UsuariosClient;
import itch.eventotch.inscripciones.dto.EventoExternoDto;
import itch.eventotch.inscripciones.dto.InscritoDto;
import itch.eventotch.inscripciones.dto.NotificacionRequestDto;
import itch.eventotch.inscripciones.dto.ReservaExternaDto;
import itch.eventotch.inscripciones.dto.ResolverValidacionDto;
import itch.eventotch.inscripciones.dto.SolicitudInscripcionDto;
import itch.eventotch.inscripciones.dto.UsuarioExternoDto;
import itch.eventotch.inscripciones.dto.ValidacionInscripcionDto;
import itch.eventotch.inscripciones.entity.Inscripcion;
import itch.eventotch.inscripciones.entity.Inscripcion.EstadoInscripcion;
import itch.eventotch.inscripciones.entity.ValidacionInscripcion;
import itch.eventotch.inscripciones.entity.ValidacionInscripcion.EstadoValidacion;
import itch.eventotch.inscripciones.mapper.InscritoMapper;
import itch.eventotch.inscripciones.repository.InscritoRepository;
import itch.eventotch.inscripciones.repository.ValidacionInscripcionRepository;
import itch.eventotch.inscripciones.service.InscritoService;
import lombok.AllArgsConstructor;

@Service
@AllArgsConstructor
public class InscritoServiceImpl implements InscritoService {

	private InscritoRepository inscritoRepository;
	private EventosClient eventosClient;
	private NotificacionClient notificacionClient;
	private UsuariosClient usuariosClient;
	private AgendaClient agendaClient;
	private ValidacionInscripcionRepository validacionRepository;

	// Inscripcion directa si es estudiante

	@Override
	@Transactional
	public InscritoDto createInscrito(InscritoDto inscritoDto) {
		System.out.println(">>> [INSCRIPCIONES] Intentando crear inscripción para Evento: " + inscritoDto.getEventoId()
				+ " y Estudiante: " + inscritoDto.getEstudianteId());

		// Validar usuario
		UsuarioExternoDto usuario;
		try {
			System.out.println(">>> [INSCRIPCIONES] Consultando a ms-usuarios: GET /api/v1/usuarios/"
					+ inscritoDto.getEstudianteId());
			usuario = usuariosClient.getUsuarioById(inscritoDto.getEstudianteId());
		} catch (Exception e) {
			System.err.println("❌ [INSCRIPCIONES] ERROR al consultar ms-usuarios:");
			e.printStackTrace();
			throw new ResponseStatusException(HttpStatus.NOT_FOUND,
					"El usuario con ID " + inscritoDto.getEstudianteId() + " no existe.");
		}

		if (!"ACTIVO".equalsIgnoreCase(usuario.getEstado())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El usuario está inactivo y no puede inscribirse.");
		}

		// solo ESTUDIANTE puede inscribirse directamente
		if (!"ESTUDIANTE".equalsIgnoreCase(usuario.getTipoUsuario())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Solo los estudiantes pueden inscribirse directamente. "
							+ "Invitados y docentes deben solicitarlo. Tu rol es: " + usuario.getTipoUsuario());
		}

		return crearInscripcionInterna(inscritoDto, usuario);
	}

	private InscritoDto crearInscripcionInterna(InscritoDto inscritoDto, UsuarioExternoDto usuario) {
		// Validar evento en ms-eventos
		EventoExternoDto evento;
		try {
			System.out.println(
					">>> [INSCRIPCIONES] Consultando a ms-eventos: GET /api/v1/eventos/" + inscritoDto.getEventoId());
			evento = eventosClient.getEventoById(inscritoDto.getEventoId());
			System.out.println(">>> [INSCRIPCIONES] Evento recibido de ms-eventos: " + evento.getTitulo()
					+ " | Estado: " + evento.getEstado());
		} catch (Exception e) {
			System.err.println("❌ [INSCRIPCIONES] ERROR al consultar ms-eventos:");
			e.printStackTrace();
			throw new ResponseStatusException(HttpStatus.NOT_FOUND,
					"Evento no encontrado con ID: " + inscritoDto.getEventoId());
		}

		if ("CANCELADO".equalsIgnoreCase(evento.getEstado()) || "FINALIZADO".equalsIgnoreCase(evento.getEstado())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"El evento no está disponible para inscripción (estado=" + evento.getEstado() + ")");
		}

		// Validar horario (futuro + al menos 1 hora antes) consultando ms-agenda
		ReservaExternaDto reservaEvento = validarHorarioEvento(inscritoDto.getEventoId());

		// Validar solapamiento con otros eventos del estudiante (excluyendo el actual)
		validarSolapamiento(inscritoDto.getEstudianteId(), inscritoDto.getEventoId(), reservaEvento);

		// Validar duplicados
		inscritoRepository
				.findByEventoIdAndEstudianteIdAndEstatus(inscritoDto.getEventoId(), inscritoDto.getEstudianteId(), 1)
				.ifPresent(i -> {
					throw new ResponseStatusException(HttpStatus.CONFLICT,
							"El estudiante ya está inscrito en este evento");
				});

		// Calcular cupo y estado final
		long inscritos = inscritoRepository.countByEventoIdAndEstadoAndEstatus(inscritoDto.getEventoId(),
				EstadoInscripcion.INSCRITO, 1);

		EstadoInscripcion estadoFinal = (inscritos >= evento.getCupoMaximo()) ? EstadoInscripcion.EN_LISTA_ESPERA
				: EstadoInscripcion.INSCRITO;

		var inactivo = inscritoRepository.findByEventoIdAndEstudianteIdAndEstatus(inscritoDto.getEventoId(),
				inscritoDto.getEstudianteId(), 0);

		Inscripcion inscripcion;
		if (inactivo.isPresent()) {
			inscripcion = inactivo.get();
			inscripcion.setEstatus(1);
			inscripcion.setEstado(estadoFinal);
			inscripcion.setFechaInscripcion(LocalDateTime.now());
		} else {
			inscritoDto.setFechaInscripcion(LocalDateTime.now());
			inscritoDto.setEstado(estadoFinal);
			inscripcion = InscritoMapper.mapToInscrito(inscritoDto);
		}

		Inscripcion guardada = inscritoRepository.save(inscripcion);
		System.out.println(">>> [INSCRIPCIONES] Inscripción guardada ID: " + guardada.getId());

		// Notificar solo si quedó INSCRITO
		if (EstadoInscripcion.INSCRITO.equals(guardada.getEstado())) {
			try {
				System.out.println(">>> [INSCRIPCIONES] Consultando a ms-notificaciones...");
				NotificacionRequestDto req = new NotificacionRequestDto();
				req.setUsuarioId(guardada.getEstudianteId());
				req.setTitulo("Confirmación de inscripción");
				req.setMensaje("Te has inscrito correctamente al evento");
				req.setTipoNotificacion("INSCRIPCION");
				req.setEventoId(guardada.getEventoId());
				notificacionClient.enviarNotificacion(req);
				System.out.println(">>> [INSCRIPCIONES] Notificación enviada exitosamente.");
			} catch (Exception e) {
				System.err.println("❌ [INSCRIPCIONES] ERROR al llamar a ms-notificaciones "
						+ "(la inscripción NO se cancela): " + e.getMessage());
			}
		} else {
			System.out.println(">>> [INSCRIPCIONES] Estudiante en LISTA DE ESPERA. No se envía confirmación.");
		}

		return InscritoMapper.mapToInscritoDto(guardada);
	}

	@Override
	public InscritoDto getInscritoById(Long id) {
		Inscripcion i = inscritoRepository.findById(id).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inscripción no encontrada con ID: " + id));
		return InscritoMapper.mapToInscritoDto(i);
	}

	@Override
	public List<InscritoDto> getAllInscritos() {
		return inscritoRepository.findAll().stream().map(InscritoMapper::mapToInscritoDto).collect(Collectors.toList());
	}

	@Override
	public List<InscritoDto> getInscripcionesByEvento(Long eventoId) {
		return inscritoRepository.findByEventoIdAndEstatus(eventoId, 1).stream().map(InscritoMapper::mapToInscritoDto)
				.collect(Collectors.toList());
	}

	@Override
	public List<InscritoDto> getInscripcionesByEstudiante(Long estudianteId) {
		return inscritoRepository.findByEstudianteIdAndEstatus(estudianteId, 1).stream()
				.map(InscritoMapper::mapToInscritoDto).collect(Collectors.toList());
	}

	// Cancelar borrar

	@Override
	@Transactional
	public InscritoDto cancelarInscrito(Long id) {
		Inscripcion i = inscritoRepository.findById(id).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inscripción no encontrada con ID: " + id));

		// Cancelar dos veces subiria a otra persona de la lista de espera y se pasaria el cupo
		if (i.getEstado() == EstadoInscripcion.CANCELADO) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "La inscripción ya estaba cancelada");
		}
		// Solo un lugar INSCRITO libera cupo; si estaba en lista de espera nadie sube
		boolean liberaCupo = i.getEstado() == EstadoInscripcion.INSCRITO;

		i.setEstado(EstadoInscripcion.CANCELADO);
		i.setEstatus(0);
		inscritoRepository.save(i);

		Optional<Inscripcion> enEspera = !liberaCupo ? Optional.empty()
				: inscritoRepository.findFirstByEventoIdAndEstadoAndEstatusOrderByFechaInscripcionAsc(i.getEventoId(),
						EstadoInscripcion.EN_LISTA_ESPERA, 1);

		if (enEspera.isPresent()) {
			Inscripcion siguiente = enEspera.get();
			siguiente.setEstado(EstadoInscripcion.INSCRITO);
			inscritoRepository.save(siguiente);

			// Notificar al promovido de lista de espera
			try {
				NotificacionRequestDto req = new NotificacionRequestDto();
				req.setUsuarioId(siguiente.getEstudianteId());
				req.setTitulo("Confirmación de inscripción");
				req.setMensaje("Se liberó un cupo y ahora estás inscrito al evento");
				req.setTipoNotificacion("INSCRIPCION");
				req.setEventoId(siguiente.getEventoId());
				notificacionClient.enviarNotificacion(req);
			} catch (Exception e) {
				System.err.println("❌ [INSCRIPCIONES] No se pudo notificar al promovido: " + e.getMessage());
			}
		}

		return InscritoMapper.mapToInscritoDto(i);
	}

	@Override
	@Transactional
	public void deleteInscrito(Long id) {
		if (!inscritoRepository.existsById(id)) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Inscripción no encontrada con ID: " + id);
		}
		inscritoRepository.deleteById(id);
	}

	// Solicitud de invitados y docentes

	@Override
	@Transactional
	public ValidacionInscripcionDto solicitarInscripcion(SolicitudInscripcionDto solicitud) {
		System.out.println(">>> [INSCRIPCIONES] Nueva solicitud de inscripción usuario=" + solicitud.getUsuarioId()
				+ " evento=" + solicitud.getEventoId());

		// Validar usuario
		UsuarioExternoDto usuario;
		try {
			usuario = usuariosClient.getUsuarioById(solicitud.getUsuarioId());
		} catch (Exception e) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND,
					"El usuario con ID " + solicitud.getUsuarioId() + " no existe.");
		}
		if (!"ACTIVO".equalsIgnoreCase(usuario.getEstado())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El usuario está inactivo.");
		}
		String tipo = usuario.getTipoUsuario();
		if (!"INVITADO".equalsIgnoreCase(tipo) && !"DOCENTE".equalsIgnoreCase(tipo)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Solo invitados o docentes necesitan solicitud. Tu rol es: " + tipo);
		}

		// Validar evento
		EventoExternoDto evento;
		try {
			evento = eventosClient.getEventoById(solicitud.getEventoId());
		} catch (Exception e) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND,
					"El evento con ID " + solicitud.getEventoId() + " no existe.");
		}
		if ("CANCELADO".equalsIgnoreCase(evento.getEstado()) || "FINALIZADO".equalsIgnoreCase(evento.getEstado())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"El evento no está disponible (estado=" + evento.getEstado() + ")");
		}

		// Validar horario
		ReservaExternaDto reservaEvento = validarHorarioEvento(solicitud.getEventoId());

		// Validar solapamiento (excluyendo el evento actual)
		validarSolapamiento(solicitud.getUsuarioId(), solicitud.getEventoId(), reservaEvento);

		// No permitir duplicado pendiente
		validacionRepository.findByUsuarioIdAndEventoIdAndEstado(solicitud.getUsuarioId(), solicitud.getEventoId(),
				EstadoValidacion.PENDIENTE).ifPresent(v -> {
					throw new ResponseStatusException(HttpStatus.CONFLICT,
							"Ya tienes una solicitud pendiente para este evento");
				});

		// Crear la solicitud
		ValidacionInscripcion v = new ValidacionInscripcion();
		v.setUsuarioId(solicitud.getUsuarioId());
		v.setEventoId(solicitud.getEventoId());
		v.setEstado(EstadoValidacion.PENDIENTE);
		v.setFechaSolicitud(LocalDateTime.now());

		ValidacionInscripcion guardada = validacionRepository.save(v);
		System.out.println(">>> [INSCRIPCIONES] Solicitud guardada ID: " + guardada.getId());
		return mapValidacionToDto(guardada);
	}

	@Override
	@Transactional
	public ValidacionInscripcionDto resolverSolicitud(Long validacionId, ResolverValidacionDto resolucion,
			Long resolutorId) {
		System.out.println(
				">>> [INSCRIPCIONES] Resolviendo solicitud ID: " + validacionId + " aceptar=" + resolucion.isAceptar());

		ValidacionInscripcion v = validacionRepository.findById(validacionId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
						"Solicitud no encontrada con ID: " + validacionId));

		if (v.getEstado() != EstadoValidacion.PENDIENTE) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"La solicitud ya fue resuelta (estado=" + v.getEstado() + ")");
		}

		v.setFechaResolucion(LocalDateTime.now());
		v.setResueltoPor(resolutorId);
		v.setMotivo(resolucion.getMotivo());

		if (resolucion.isAceptar()) {
			// Crear la inscripción real sin validar rol (ya fue aprobada)
			try {
				UsuarioExternoDto usuario = usuariosClient.getUsuarioById(v.getUsuarioId());
				InscritoDto inscritoDto = new InscritoDto();
				inscritoDto.setEventoId(v.getEventoId());
				inscritoDto.setEstudianteId(v.getUsuarioId());
				crearInscripcionInterna(inscritoDto, usuario);
				v.setEstado(EstadoValidacion.ACEPTADO);
			} catch (ResponseStatusException e) {
				throw new ResponseStatusException(HttpStatus.CONFLICT,
						"No se pudo crear la inscripción: " + e.getReason());
			}
		} else {
			v.setEstado(EstadoValidacion.DENEGADO);
		}

		return mapValidacionToDto(validacionRepository.save(v));
	}

	// El invitado o docente retira su propia solicitud mientras sigue PENDIENTE.
	// Si ya la aceptaron, lo que se cancela es la inscripcion (PATCH /inscripciones/{id}/cancelar).
	@Override
	@Transactional
	public ValidacionInscripcionDto cancelarSolicitud(Long validacionId, Long usuarioId, boolean esAdministrador) {
		ValidacionInscripcion v = validacionRepository.findById(validacionId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
						"Solicitud no encontrada con ID: " + validacionId));

		if (!esAdministrador && !v.getUsuarioId().equals(usuarioId)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo puedes cancelar tus propias solicitudes");
		}
		if (v.getEstado() == EstadoValidacion.ACEPTADO) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"La solicitud ya fue aceptada: cancela tu inscripción al evento");
		}
		if (v.getEstado() != EstadoValidacion.PENDIENTE) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"La solicitud ya no está pendiente (estado=" + v.getEstado() + ")");
		}

		v.setEstado(EstadoValidacion.CANCELADO);
		v.setFechaResolucion(LocalDateTime.now());
		v.setResueltoPor(usuarioId);
		v.setMotivo("Cancelada por el solicitante");
		System.out.println(">>> [INSCRIPCIONES] Solicitud ID " + validacionId + " cancelada por usuario " + usuarioId);
		return mapValidacionToDto(validacionRepository.save(v));
	}

	@Override
	public List<ValidacionInscripcionDto> listarSolicitudesPendientes() {
		return validacionRepository.findByEstadoOrderByFechaSolicitudAsc(EstadoValidacion.PENDIENTE).stream()
				.map(this::mapValidacionToDto).collect(Collectors.toList());
	}

	@Override
	public List<ValidacionInscripcionDto> listarSolicitudesPorUsuario(Long usuarioId) {
		return validacionRepository.findByUsuarioIdOrderByFechaSolicitudDesc(usuarioId).stream()
				.map(this::mapValidacionToDto).collect(Collectors.toList());
	}

	// Helpers de apoyo

	/**
	 * Consulta ms-agenda, toma la primera reserva RESERVADA y valida que el evento
	 * sea futuro y que falte al menos 1 hora para que inicie.
	 *
	 * Incluye logs de diagnóstico para saber exactamente qué reserva se recibió y
	 * cuánto tiempo falta para el inicio.
	 */
	private ReservaExternaDto validarHorarioEvento(Long eventoId) {
		List<ReservaExternaDto> reservas;
		try {
			System.out.println(">>> [INSCRIPCIONES] Consultando a ms-agenda: GET /api/v1/reservas/evento/" + eventoId);
			reservas = agendaClient.getReservasByEvento(eventoId);
		} catch (Exception e) {
			System.err.println("❌ [INSCRIPCIONES] ERROR al consultar ms-agenda:");
			e.printStackTrace();
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
					"No se pudo consultar la agenda del evento " + eventoId);
		}

		System.out.println(">>> [INSCRIPCIONES] Reservas recibidas para evento " + eventoId + ": "
				+ (reservas == null ? "null" : reservas.size()));

		if (reservas != null) {
			for (ReservaExternaDto r : reservas) {
				System.out.println("    - reserva id=" + r.getId() + " estado=" + r.getEstado() + " fecha="
						+ r.getFecha() + " inicio=" + r.getHoraInicio() + " fin=" + r.getHoraFin());
			}
		}

		ReservaExternaDto reserva = reservas.stream().filter(r -> "RESERVADA".equalsIgnoreCase(r.getEstado()))
				.findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
						"El evento no tiene un horario reservado en la agenda"));

		if (reserva.getFecha() == null || reserva.getHoraInicio() == null || reserva.getHoraFin() == null) {
			throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
					"La reserva del evento no tiene fecha u horario completos");
		}

		LocalDateTime ahora = LocalDateTime.now();
		LocalDateTime inicio = LocalDateTime.of(reserva.getFecha(), reserva.getHoraInicio());

		long minutosRestantes = Duration.between(ahora, inicio).toMinutes();
		System.out.println(">>> [INSCRIPCIONES] Validando horario → ahora=" + ahora + " | inicioEvento=" + inicio
				+ " | minutosRestantes=" + minutosRestantes);

		if (inicio.isBefore(ahora)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"El evento ya inició o ya pasó. No se puede inscribir.");
		}
		if (inicio.isBefore(ahora.plusHours(1))) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Las inscripciones cierran 1 hora antes del inicio del evento.");
		}
		return reserva;
	}

	/**
	 * Revisa las inscripciones activas del estudiante y detecta si alguna se solapa
	 * con la reserva del evento nuevo. Se EXCLUYE el evento actual para evitar
	 * falsos positivos por auto-solapamiento (p. ej. al resolver una solicitud
	 * cuando ya existía una inscripción en lista de espera al mismo evento).
	 */
	private void validarSolapamiento(Long estudianteId, Long eventoIdActual, ReservaExternaDto reservaNueva) {
		List<InscritoDto> inscripciones = getInscripcionesByEstudiante(estudianteId);

		for (InscritoDto otra : inscripciones) {
			// ✅ Saltar el mismo evento: evita auto-solapamiento
			if (otra.getEventoId() != null && otra.getEventoId().equals(eventoIdActual)) {
				continue;
			}

			// ✅ Solo estados que realmente ocupan horario
			if (otra.getEstado() == null || otra.getEstado() == EstadoInscripcion.CANCELADO) {
				continue;
			}

			System.out.println("🔍 [SOLAPAMIENTO] Comparando evento nuevo=" + eventoIdActual
					+ " contra inscripción evento=" + otra.getEventoId() + " estado=" + otra.getEstado());

			List<ReservaExternaDto> reservasOtra;
			try {
				reservasOtra = agendaClient.getReservasByEvento(otra.getEventoId());
			} catch (Exception e) {
				System.err.println("⚠️ [INSCRIPCIONES] No se pudo validar solapamiento con evento " + otra.getEventoId()
						+ ": " + e.getMessage());
				continue;
			}

			ReservaExternaDto reservaOtra = reservasOtra.stream()
					.filter(r -> "RESERVADA".equalsIgnoreCase(r.getEstado())).findFirst().orElse(null);

			if (reservaOtra == null || reservaOtra.getFecha() == null || reservaOtra.getHoraInicio() == null
					|| reservaOtra.getHoraFin() == null) {
				continue;
			}

			// ✅ Comparar por fecha (LocalDate.equals es seguro si ambos son LocalDate)
			if (!reservaOtra.getFecha().equals(reservaNueva.getFecha())) {
				continue;
			}

			// ✅ Ignorar reservas con horario inválido (inicio >= fin)
			if (!reservaOtra.getHoraInicio().isBefore(reservaOtra.getHoraFin())) {
				continue;
			}

			boolean seSolapan = reservaNueva.getHoraInicio().isBefore(reservaOtra.getHoraFin())
					&& reservaOtra.getHoraInicio().isBefore(reservaNueva.getHoraFin());

			if (seSolapan) {
				throw new ResponseStatusException(HttpStatus.CONFLICT,
						"Ya tienes una inscripción a otro evento en el mismo horario (evento " + otra.getEventoId()
								+ ")");
			}
		}
	}

	private ValidacionInscripcionDto mapValidacionToDto(ValidacionInscripcion v) {
		ValidacionInscripcionDto dto = new ValidacionInscripcionDto();
		dto.setId(v.getId());
		dto.setUsuarioId(v.getUsuarioId());
		dto.setEventoId(v.getEventoId());
		dto.setEstado(v.getEstado().name());
		dto.setFechaSolicitud(v.getFechaSolicitud());
		dto.setFechaResolucion(v.getFechaResolucion());
		dto.setResueltoPor(v.getResueltoPor());
		dto.setMotivo(v.getMotivo());
		return dto;
	}
}