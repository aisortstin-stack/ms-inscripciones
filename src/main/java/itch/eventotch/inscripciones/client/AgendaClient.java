package itch.eventotch.inscripciones.client;

import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import itch.eventotch.inscripciones.dto.ReservaExternaDto;

@FeignClient(name = "ms-agenda")
public interface AgendaClient {

	@GetMapping("/api/v1/reservas/evento/{eventoId}")
	List<ReservaExternaDto> getReservasByEvento(@PathVariable Long eventoId);
}