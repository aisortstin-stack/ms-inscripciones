package itch.eventotch.inscripciones.client;

import itch.eventotch.inscripciones.dto.UsuarioExternoDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "ms-usuarios")
public interface UsuariosClient {

	@GetMapping("/api/v1/usuarios/{id}")
	UsuarioExternoDto getUsuarioById(@PathVariable("id") Long id);
}