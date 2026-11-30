package itch.eventotch.inscripciones.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotificacionRequestDto {
    private Long usuarioId;
    private String titulo;
    private String mensaje;
    private String tipoNotificacion;
    private Long eventoId;
}