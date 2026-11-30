package itch.eventotch.inscripciones.repository;

import itch.eventotch.inscripciones.entity.Inscripcion;
import itch.eventotch.inscripciones.entity.Inscripcion.EstadoInscripcion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface InscritoRepository extends JpaRepository<Inscripcion, Long> {

	Optional<Inscripcion> findByEventoIdAndEstudianteIdAndEstatus(Long eventoId, Long estudianteId, Integer estatus);

	long countByEventoIdAndEstadoAndEstatus(Long eventoId, EstadoInscripcion estado, Integer estatus);

	List<Inscripcion> findByEventoIdAndEstatus(Long eventoId, Integer estatus);

	List<Inscripcion> findByEstudianteIdAndEstatus(Long estudianteId, Integer estatus);

	// Busca al primero en la lista de espera por fecha de inscripción
	Optional<Inscripcion> findFirstByEventoIdAndEstadoAndEstatusOrderByFechaInscripcionAsc(Long eventoId,
			EstadoInscripcion estado, Integer estatus);
}