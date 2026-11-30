package itch.eventotch.inscripciones.client;

import itch.eventotch.inscripciones.dto.EventoExternoDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "ms-eventos")
public interface EventosClient {

    @GetMapping("/api/v1/eventos/{id}")
    EventoExternoDto getEventoById(@PathVariable("id") Long id);
}