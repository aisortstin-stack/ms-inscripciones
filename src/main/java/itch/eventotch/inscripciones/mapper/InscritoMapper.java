package itch.eventotch.inscripciones.mapper;

import itch.eventotch.inscripciones.dto.InscritoDto;
import itch.eventotch.inscripciones.entity.Inscripcion;

public class InscritoMapper {

    public static InscritoDto mapToInscritoDto(Inscripcion i) {
        return new InscritoDto(
            i.getId(),
            i.getEventoId(),
            i.getEstudianteId(),
            i.getFechaInscripcion(),
            i.getEstado()
        );
    }

    public static Inscripcion mapToInscrito(InscritoDto d) {
        return new Inscripcion(
            d.getId(),
            d.getEventoId(),
            d.getEstudianteId(),
            d.getFechaInscripcion(),
            d.getEstado(),
            1
        );
    }
}