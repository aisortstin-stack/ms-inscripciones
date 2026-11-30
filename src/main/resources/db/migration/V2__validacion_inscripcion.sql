-- Solicitudes de inscripcion de invitados y docentes (entidad ValidacionInscripcion).
-- IF NOT EXISTS: en la base que ya la tenia no hace nada.
CREATE TABLE IF NOT EXISTS validacion_inscripcion (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    usuario_id BIGINT NOT NULL,
    evento_id BIGINT NOT NULL,
    estado VARCHAR(20) NOT NULL,
    fecha_solicitud DATETIME NOT NULL,
    fecha_resolucion DATETIME NULL,
    resuelto_por BIGINT NULL,
    motivo VARCHAR(500) NULL
);
