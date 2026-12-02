package itch.eventotch.inscripciones.entity;

import java.time.LocalDateTime;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "validacion_inscripcion")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ValidacionInscripcion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "evento_id", nullable = false)
    private Long eventoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoValidacion estado = EstadoValidacion.PENDIENTE;

    @Column(name = "fecha_solicitud", nullable = false)
    private LocalDateTime fechaSolicitud;

    @Column(name = "fecha_resolucion")
    private LocalDateTime fechaResolucion;

    @Column(name = "resuelto_por")
    private Long resueltoPor;

    @Column(length = 500)
    private String motivo;

    public enum EstadoValidacion {
        // CANCELADO: el propio solicitante la retiro antes de que la resolvieran
        PENDIENTE, ACEPTADO, DENEGADO, CANCELADO
    }
}