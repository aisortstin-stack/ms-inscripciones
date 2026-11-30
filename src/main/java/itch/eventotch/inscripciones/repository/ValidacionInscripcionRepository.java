package itch.eventotch.inscripciones.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import itch.eventotch.inscripciones.entity.ValidacionInscripcion;
import itch.eventotch.inscripciones.entity.ValidacionInscripcion.EstadoValidacion;

public interface ValidacionInscripcionRepository extends JpaRepository<ValidacionInscripcion, Long> {

	Optional<ValidacionInscripcion> findByUsuarioIdAndEventoIdAndEstado(Long usuarioId, Long eventoId,
			EstadoValidacion estado);

	List<ValidacionInscripcion> findByEstadoOrderByFechaSolicitudAsc(EstadoValidacion estado);

	List<ValidacionInscripcion> findByUsuarioIdOrderByFechaSolicitudDesc(Long usuarioId);
}