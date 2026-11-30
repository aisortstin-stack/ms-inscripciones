package itch.eventotch.inscripciones.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import itch.eventotch.inscripciones.dto.NotificacionRequestDto;

@FeignClient(name = "ms-notificaciones")
public interface NotificacionClient {

    @PostMapping("/api/v1/notificaciones")
    void enviarNotificacion(@RequestBody NotificacionRequestDto request);
}