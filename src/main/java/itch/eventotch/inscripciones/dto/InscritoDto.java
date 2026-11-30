package itch.eventotch.inscripciones.dto;

import itch.eventotch.inscripciones.entity.Inscripcion.EstadoInscripcion;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class InscritoDto {
    private Long id;
    private Long eventoId;
    private Long estudianteId;
    private LocalDateTime fechaInscripcion;
    private EstadoInscripcion estado;
}