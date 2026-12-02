package itch.eventotch.inscripciones.config;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import itch.eventotch.inscripciones.client.AuthClient;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

	@Bean
	public SecurityFilterChain filterChain(HttpSecurity http, JwtService jwtService, AuthClient authClient,
			@Value("${auth.validar-sesion:true}") boolean validarSesion) throws Exception {
		http.cors(Customizer.withDefaults()).csrf(AbstractHttpConfigurer::disable)
				.httpBasic(AbstractHttpConfigurer::disable).formLogin(AbstractHttpConfigurer::disable)
				.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> {
					Object motivo = req.getAttribute(JwtAuthFilter.ATRIBUTO_ERROR);
					error(req, res, 401, "NO_AUTENTICADO",
							motivo != null ? motivo.toString() : "Falta el token de autenticacion");
				}).accessDeniedHandler((req, res, ex) -> {
					var quien = SecurityContextHolder.getContext().getAuthentication();
					if (quien != null && quien.getPrincipal() instanceof UsuarioAutenticado u && u.faltaDosPasos()) {
						error(req, res, 403, "DOS_PASOS_REQUERIDO", DosPasosObligatorio.MENSAJE);
					} else {
						error(req, res, 403, "SIN_PERMISO", "Tu rol no tiene acceso a esta accion");
					}
				}))
				.authorizeHttpRequests(auth -> auth.requestMatchers("/actuator/health", "/actuator/health/**", "/error")
						.permitAll().requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**")
						.permitAll()

						// Solicitudes
						.requestMatchers(HttpMethod.POST, "/api/v1/inscripciones/solicitudes")
						.hasAnyRole("INVITADO", "DOCENTE", "ADMINISTRADOR")
						.requestMatchers(HttpMethod.GET, "/api/v1/inscripciones/solicitudes/pendientes")
						.hasAnyRole("ORGANIZADOR", "ADMINISTRADOR")
						.requestMatchers(HttpMethod.GET, "/api/v1/inscripciones/solicitudes/usuario/**").authenticated()
						.requestMatchers(HttpMethod.PATCH, "/api/v1/inscripciones/solicitudes/*/resolver")
						.hasAnyRole("ORGANIZADOR", "ADMINISTRADOR")
						// Cada quien cancela solo la suya (lo revisa el servicio)
						.requestMatchers(HttpMethod.PATCH, "/api/v1/inscripciones/solicitudes/*/cancelar")
						.hasAnyRole("INVITADO", "DOCENTE", "ADMINISTRADOR")

						// Inscripciones
						.requestMatchers(HttpMethod.POST, "/api/v1/inscripciones")
						.hasAnyRole("ESTUDIANTE", "ADMINISTRADOR")
						.requestMatchers(HttpMethod.GET, "/api/v1/inscripciones")
						.hasAnyRole("ORGANIZADOR", "ADMINISTRADOR")
						.requestMatchers(HttpMethod.GET, "/api/v1/inscripciones/evento/**")
						.hasAnyRole("ORGANIZADOR", "ADMINISTRADOR")
						// Invitados y docentes tambien: su inscripcion se crea al aceptar su solicitud.
						// El controlador revisa que la inscripcion sea de quien la cancela.
						.requestMatchers(HttpMethod.PATCH, "/api/v1/inscripciones/*/cancelar")
						.hasAnyRole("ESTUDIANTE", "INVITADO", "DOCENTE", "ADMINISTRADOR")
						.requestMatchers(HttpMethod.DELETE, "/api/v1/inscripciones/**").hasRole("ADMINISTRADOR")
						.anyRequest().authenticated())
				.addFilterBefore(new JwtAuthFilter(jwtService, validarSesion ? authClient : null),
						UsernamePasswordAuthenticationFilter.class);
		return http.build();
	}

	private static void error(HttpServletRequest req, HttpServletResponse res, int status, String error, String mensaje)
			throws IOException {
		res.setStatus(status);
		res.setContentType("application/json;charset=UTF-8");
		res.getWriter()
				.write("{\"timestamp\":\"" + LocalDateTime.now(ZoneId.of("America/Mexico_City")).withNano(0)
						+ "\",\"status\":" + status + ",\"error\":\"" + error + "\",\"message\":\""
						+ mensaje.replace("\"", "'") + "\",\"path\":\"" + req.getRequestURI() + "\",\"details\":[]}");
	}
}